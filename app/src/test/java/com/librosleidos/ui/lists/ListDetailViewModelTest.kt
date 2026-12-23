package com.librosleidos.ui.lists

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.BookRepository
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.LeaveOrRemoveMemberUseCase
import com.librosleidos.ui.MainDispatcherRule
import com.librosleidos.ui.list.SearchUiState
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Spec shared-book-lists: Equal Members, Books Are Copies, Remove Member, Offline Behavior of Lists. */
class ListDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val me = Member("u1", "Reader u1")
    private val ana = Member("u2", "Ana")
    private val dune =
        Book("b1", "Dune", "Frank Herbert", null, Rating(9), "Great.", LocalDate.of(2026, 1, 15))

    private val kindred =
        Book("w1", "Kindred", "Octavia E. Butler", null, null, "", null, EntryStatus.WISHLIST)

    private val repository =
        FakeLists(lists = listOf(SharedList("l1", "Club")), members = listOf(me, ana))
    private val listBooks = FakeBookRepository()
    private val personalBooks = FakeBookRepository(seed = listOf(dune))

    private fun viewModel() = ListDetailViewModel(
        listId = "l1",
        repository = repository,
        listEntries = listBooks,
        personalEntries = personalBooks,
        leaveOrRemove = LeaveOrRemoveMemberUseCase(repository),
        currentMember = { me }
    )

    @Test
    fun `shows the list name, its members and its books`() = runTest {
        listBooks.save(dune)
        val state = viewModel().uiState.value

        assertEquals("Club", state.name)
        assertEquals(listOf(me, ana), state.members)
        assertEquals(listOf(dune), state.entries)
        assertEquals("u1", state.selfUid)
    }

    @Test
    fun `removing another member keeps the user on the list`() {
        val vm = viewModel()

        vm.onRemoveMember("u2")

        assertEquals(listOf("removeMember:u2"), repository.calls)
        assertEquals(listOf(me), vm.uiState.value.members)
        assertFalse(vm.uiState.value.left)
    }

    @Test
    fun `leaving as the sole member runs the cascade and leaves the screen`() {
        repository.members = listOf(me)
        val vm = viewModel()

        vm.onRemoveMember("u1")

        assertEquals(listOf("deleteList:l1"), repository.calls)
        assertTrue(vm.uiState.value.left)
    }

    @Test
    fun `copying a personal book stores an identical independent copy in the list`() = runTest {
        val vm = viewModel()

        vm.onCopyRequested()
        assertTrue(vm.uiState.value.showCopyPicker)
        assertEquals(listOf(dune), vm.uiState.value.personalEntries)
        vm.onCopyEntry("b1")

        assertEquals(dune, listBooks.findById("b1"))
        assertFalse(vm.uiState.value.showCopyPicker)
        assertEquals(dune, personalBooks.findById("b1"))
    }

    /** want-to-read task 2b.3 (design D3, D15, S10): the copy picker holds finished books only. */
    @Test
    fun `the copy picker offers finished books and not the wishlist`() = runTest {
        personalBooks.save(kindred)
        val vm = viewModel()

        vm.onCopyRequested()

        assertEquals(listOf(dune), vm.uiState.value.personalEntries)
    }

    /**
     * The empty [ListDetailUiState.personalEntries] is the state that makes the picker show
     * "You have no books to copy."; the message itself is asserted on screen in
     * [ListDetailRouteTest] (2b review R2-001/R3-001).
     */
    @Test
    fun `only wishlist books leave the copy picker empty`() = runTest {
        personalBooks.delete("b1")
        personalBooks.save(kindred)
        val vm = viewModel()

        vm.onCopyRequested()

        assertTrue(vm.uiState.value.showCopyPicker)
        assertEquals(emptyList<Book>(), vm.uiState.value.personalEntries)
    }

    /** want-to-read task 3.4 (design D15, S10): a stale or forged wishlist id copies nothing. */
    @Test
    fun `copying the id of a wishlist book copies nothing`() = runTest {
        personalBooks.save(kindred)
        val vm = viewModel()
        vm.onCopyRequested()

        vm.onCopyEntry("w1")

        assertEquals(0, listBooks.saveCount)
        assertEquals(null, listBooks.findById("w1"))
        assertFalse(vm.uiState.value.showCopyPicker)
        assertEquals(null, vm.uiState.value.message)
        assertEquals(kindred, personalBooks.findById("w1"))
    }

    @Test
    fun `offline removal says it needs a connection`() {
        val vm = viewModel()
        repository.online = false

        vm.onRemoveMember("u2")

        assertEquals(ListsMessages.NEEDS_CONNECTION, vm.uiState.value.message)
        assertEquals(listOf(me, ana), vm.uiState.value.members)
    }

    @Test
    fun `members that cannot load offline surface the connection message`() {
        repository.online = false

        assertEquals(ListsMessages.NEEDS_CONNECTION, viewModel().uiState.value.message)
    }

    @Test
    fun `a cold cache that first emits no lists neither leaves nor shows wrong state`() {
        val vm = ListDetailViewModel(
            listId = "l1",
            repository = FakeLists(lists = emptyList(), members = listOf(me, ana)),
            listEntries = listBooks,
            personalEntries = personalBooks,
            leaveOrRemove = LeaveOrRemoveMemberUseCase(repository),
            currentMember = { me }
        )

        assertFalse(vm.uiState.value.left)
        assertEquals("", vm.uiState.value.name)
        assertEquals(null, vm.uiState.value.message)
    }

    @Test
    fun `a failing lists stream shows a generic message instead of crashing`() {
        repository.failure = IllegalStateException("stream")

        val state = viewModel().uiState.value

        assertEquals(ListsMessages.GENERIC_ERROR, state.message)
        assertFalse(state.left)
    }

    @Test
    fun `a failing books stream shows a generic message instead of crashing`() {
        val vm = ListDetailViewModel(
            listId = "l1",
            repository = repository,
            listEntries = FailingBooks(),
            personalEntries = personalBooks,
            leaveOrRemove = LeaveOrRemoveMemberUseCase(repository),
            currentMember = { me }
        )

        assertEquals(ListsMessages.GENERIC_ERROR, vm.uiState.value.message)
    }

    @Test
    fun `a removal failing for another reason shows a generic message and stays`() {
        val vm = viewModel()
        repository.failure = IllegalStateException("boom")

        vm.onRemoveMember("u1")

        assertEquals(ListsMessages.GENERIC_ERROR, vm.uiState.value.message)
        assertFalse(vm.uiState.value.left)
    }

    @Test
    fun `a copy failing for any reason shows a generic message`() {
        val vm = ListDetailViewModel(
            listId = "l1",
            repository = repository,
            listEntries = FailingBooks(),
            personalEntries = personalBooks,
            leaveOrRemove = LeaveOrRemoveMemberUseCase(repository),
            currentMember = { me }
        )

        vm.onCopyEntry("b1")

        assertEquals(ListsMessages.GENERIC_ERROR, vm.uiState.value.message)
    }

    private val cien = Book(
        "c",
        "Cien años de soledad",
        "Gabriel García Márquez",
        null,
        Rating(9),
        "",
        LocalDate.of(2025, 3, 2)
    )
    private val rayuela =
        Book("r", "Rayuela", "Julio Cortázar", null, null, "", LocalDate.of(2025, 2, 1))
    private val casa = Book(
        "k",
        "La casa de los espíritus",
        "Isabel Allende",
        null,
        Rating(6),
        "",
        LocalDate.of(2025, 1, 10)
    )

    /** Task 3.1.1. Spec shared-book-lists "Search a List's Books" (Search narrows the list's books). */
    @Test
    fun `searching narrows only the list's books and keeps members and name`() = runTest {
        listBooks.save(cien)
        listBooks.save(rayuela)
        val vm = viewModel()
        assertEquals(SearchUiState(), vm.searchState.value)

        vm.onSearchOpened()
        vm.onSearchQueryChanged("garcia")

        assertEquals(SearchUiState(isOpen = true, query = "garcia"), vm.searchState.value)
        val state = vm.uiState.value
        assertEquals(listOf(cien), state.entries)
        assertTrue(state.isSearchActive)
        assertEquals("Club", state.name)
        assertEquals(listOf(me, ana), state.members)
    }

    /** Spec shared-book-lists (Accent- and case-insensitive on the list). */
    @Test
    fun `an upper-case unaccented query finds the accented author`() = runTest {
        listBooks.save(cien)
        listBooks.save(rayuela)
        val vm = viewModel()

        vm.onSearchQueryChanged("CORTAZAR")

        assertEquals(listOf(rayuela), vm.uiState.value.entries)
    }

    /** Spec shared-book-lists (Order kept on the list). */
    @Test
    fun `matching books stay newest first`() = runTest {
        listBooks.save(casa)
        listBooks.save(cien)
        listBooks.save(rayuela)
        val vm = viewModel()

        vm.onSearchQueryChanged("a")

        assertEquals(listOf(cien, rayuela, casa), vm.uiState.value.entries)
    }

    /** Spec shared-book-lists (No matches on the list): an empty result, not an error. */
    @Test
    fun `a query nothing matches leaves no books and no message`() = runTest {
        listBooks.save(cien)
        val vm = viewModel()

        vm.onSearchQueryChanged("zzz")

        assertEquals(emptyList<Book>(), vm.uiState.value.entries)
        assertTrue(vm.uiState.value.isSearchActive)
        assertEquals(null, vm.uiState.value.message)
    }

    @Test
    fun `a blank query is not a search`() = runTest {
        listBooks.save(cien)
        listBooks.save(rayuela)
        val vm = viewModel()

        vm.onSearchQueryChanged("   ")

        assertEquals(listOf(cien, rayuela), vm.uiState.value.entries)
        assertFalse(vm.uiState.value.isSearchActive)
    }

    @Test
    fun `a later list emission is searched too`() = runTest {
        listBooks.save(cien)
        val vm = viewModel()
        vm.onSearchQueryChanged("cortazar")
        assertEquals(emptyList<Book>(), vm.uiState.value.entries)

        listBooks.save(rayuela)

        assertEquals(listOf(rayuela), vm.uiState.value.entries)
    }

    /** Task 3.2.2 TRIANGULATE: the copy picker always lists every personal book. */
    @Test
    fun `the copy picker is never searched`() = runTest {
        val vm = viewModel()

        vm.onSearchQueryChanged("zzz")
        vm.onCopyRequested()

        assertEquals(listOf(dune), vm.uiState.value.personalEntries)
    }

    /** Spec shared-book-lists (Close restores the list's books). */
    @Test
    fun `closing the search clears it and restores every list book`() = runTest {
        listBooks.save(cien)
        listBooks.save(rayuela)
        val vm = viewModel()
        vm.onSearchOpened()
        vm.onSearchQueryChanged("garcia")

        vm.onSearchClosed()

        assertEquals(SearchUiState(), vm.searchState.value)
        assertEquals(listOf(cien, rayuela), vm.uiState.value.entries)
        assertFalse(vm.uiState.value.isSearchActive)
    }

    private class FailingBooks : BookRepository {
        override fun observe(
            sort: BookSort,
            minRating: Int?,
            fromEpochDay: Long?,
            status: EntryStatus
        ): Flow<List<Book>> = flow { error("stream") }

        override suspend fun findById(id: String): Book? = null

        override suspend fun save(entry: Book) = error("write")

        override suspend fun delete(id: String) = Unit
    }
}

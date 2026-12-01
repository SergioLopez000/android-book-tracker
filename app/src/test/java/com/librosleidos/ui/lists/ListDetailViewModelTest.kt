package com.librosleidos.ui.lists

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.BookRepository
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.LeaveOrRemoveMemberUseCase
import com.librosleidos.ui.MainDispatcherRule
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
        Book("b1", "Dune", "Frank Herbert", null, Rating(4.5f), "Great.", LocalDate.of(2026, 1, 15))

    private val repository =
        FakeLists(lists = listOf(SharedList("l1", "Club")), members = listOf(me, ana))
    private val listBooks = FakeBookRepository()
    private val personalBooks = FakeBookRepository(seed = listOf(dune))

    private fun viewModel() = ListDetailViewModel(
        listId = "l1",
        repository = repository,
        listBooks = listBooks,
        personalBooks = personalBooks,
        leaveOrRemove = LeaveOrRemoveMemberUseCase(repository),
        currentMember = { me }
    )

    @Test
    fun `shows the list name, its members and its books`() = runTest {
        listBooks.save(dune)
        val state = viewModel().uiState.value

        assertEquals("Club", state.name)
        assertEquals(listOf(me, ana), state.members)
        assertEquals(listOf(dune), state.books)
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
        assertEquals(listOf(dune), vm.uiState.value.personalBooks)
        vm.onCopyBook("b1")

        assertEquals(dune, listBooks.findById("b1"))
        assertFalse(vm.uiState.value.showCopyPicker)
        assertEquals(dune, personalBooks.findById("b1"))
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
            listBooks = listBooks,
            personalBooks = personalBooks,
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
            listBooks = FailingBooks(),
            personalBooks = personalBooks,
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
            listBooks = FailingBooks(),
            personalBooks = personalBooks,
            leaveOrRemove = LeaveOrRemoveMemberUseCase(repository),
            currentMember = { me }
        )

        vm.onCopyBook("b1")

        assertEquals(ListsMessages.GENERIC_ERROR, vm.uiState.value.message)
    }

    private class FailingBooks : BookRepository {
        override fun observeBooks(
            sort: BookSort,
            minRating: Float,
            fromEpochDay: Long?
        ): Flow<List<Book>> = flow { error("stream") }

        override suspend fun findById(id: String): Book? = null

        override suspend fun save(book: Book) = error("write")

        override suspend fun delete(id: String) = Unit
    }
}

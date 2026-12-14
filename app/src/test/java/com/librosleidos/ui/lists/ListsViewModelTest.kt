package com.librosleidos.ui.lists

import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.usecase.CreateListUseCase
import com.librosleidos.ui.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Spec shared-book-lists: Create List, Equal Members, Delete List, Offline Behavior of Lists. */
class ListsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val me = Member("u1", "Reader u1")
    private val club = SharedList("l1", "Club")

    private fun viewModel(repository: FakeLists) = ListsViewModel(
        repository,
        CreateListUseCase(repository, newId = {
            "new"
        }),
        currentMember = { me }
    )

    @Test
    fun `the lists of the user are exposed`() {
        val vm = viewModel(FakeLists(lists = listOf(club)))

        assertEquals(listOf(club), vm.uiState.value.lists)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `creating a list closes the dialog and makes the user the first member`() {
        val repository = FakeLists()
        val vm = viewModel(repository)

        vm.onCreateRequested()
        assertTrue(vm.uiState.value.showCreateDialog)
        vm.onCreateConfirmed("  Friends  ")

        assertFalse(vm.uiState.value.showCreateDialog)
        assertEquals(SharedList("new", "Friends") to me, repository.created.single())
        assertEquals(listOf(SharedList("new", "Friends")), vm.uiState.value.lists)
    }

    @Test
    fun `a blank name keeps the dialog open with an error`() {
        val repository = FakeLists()
        val vm = viewModel(repository)

        vm.onCreateRequested()
        vm.onCreateConfirmed("   ")

        assertTrue(vm.uiState.value.showCreateDialog)
        assertNotNull(vm.uiState.value.createError)
        assertTrue(repository.created.isEmpty())
    }

    @Test
    fun `creating offline says it needs a connection`() {
        val repository = FakeLists().apply { online = false }
        val vm = viewModel(repository)

        vm.onCreateRequested()
        vm.onCreateConfirmed("Friends")

        assertEquals(ListsMessages.NEEDS_CONNECTION, vm.uiState.value.message)
    }

    @Test
    fun `deleting a list needs confirmation and runs the cascade`() {
        val repository = FakeLists(lists = listOf(club))
        val vm = viewModel(repository)

        vm.onDeleteRequested("l1")
        assertEquals("l1", vm.uiState.value.pendingDeleteId)
        vm.onDeleteConfirmed()

        assertNull(vm.uiState.value.pendingDeleteId)
        assertEquals(listOf("deleteList:l1"), repository.calls)
        assertTrue(vm.uiState.value.lists.isEmpty())
    }

    @Test
    fun `cancelling the confirmation deletes nothing`() {
        val repository = FakeLists(lists = listOf(club))
        val vm = viewModel(repository)

        vm.onDeleteRequested("l1")
        vm.onDeleteCancelled()

        assertNull(vm.uiState.value.pendingDeleteId)
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun `deleting offline says it needs a connection and keeps the list`() {
        val repository = FakeLists(lists = listOf(club)).apply { online = false }
        val vm = viewModel(repository)

        vm.onDeleteRequested("l1")
        vm.onDeleteConfirmed()

        assertEquals(ListsMessages.NEEDS_CONNECTION, vm.uiState.value.message)
        assertEquals(listOf(club), vm.uiState.value.lists)
    }

    @Test
    fun `the create dialog preselects Books by default`() {
        val vm = viewModel(FakeLists())

        vm.onCreateRequested()

        assertEquals(ListKind.BOOKS, vm.uiState.value.createKind)
    }

    @Test
    fun `requesting creation from Movies preselects Movies`() {
        val vm = viewModel(FakeLists())

        vm.onCreateRequested(ListKind.MOVIES)

        assertEquals(ListKind.MOVIES, vm.uiState.value.createKind)
    }

    @Test
    fun `the kind can be changed before confirming and the list is created with it`() {
        val repository = FakeLists()
        val vm = viewModel(repository)

        vm.onCreateRequested(ListKind.MOVIES)
        vm.onCreateKindSelected(ListKind.BOOKS)
        assertEquals(ListKind.BOOKS, vm.uiState.value.createKind)
        vm.onCreateKindSelected(ListKind.MOVIES)
        vm.onCreateConfirmed("Film club")

        assertEquals(
            SharedList("new", "Film club", ListKind.MOVIES) to me,
            repository.created.single()
        )
    }

    @Test
    fun `reopening the dialog resets the kind to the requested one`() {
        val vm = viewModel(FakeLists())

        vm.onCreateRequested(ListKind.MOVIES)
        vm.onCreateDismissed()
        vm.onCreateRequested()

        assertEquals(ListKind.BOOKS, vm.uiState.value.createKind)
    }
}

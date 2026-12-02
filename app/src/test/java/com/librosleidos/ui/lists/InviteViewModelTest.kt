package com.librosleidos.ui.lists

import com.librosleidos.data.firebase.NeedsConnectionException
import com.librosleidos.domain.port.InviteCodeGenerator
import com.librosleidos.domain.usecase.CreateInviteUseCase
import com.librosleidos.domain.usecase.FakeInviteRepository
import com.librosleidos.ui.MainDispatcherRule
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Spec shared-book-lists "Invite Codes": the creator sees the code, its expiry, and can copy or share it. */
class InviteViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val now = Instant.parse("2026-03-01T10:00:00Z")
    private val repository = FakeInviteRepository()
    private val generator = object : InviteCodeGenerator {
        override fun newCode(): String = "ABCDEFGH2345"
    }

    private fun viewModel() = InviteViewModel(
        "l1",
        CreateInviteUseCase(repository, generator) {
            now
        }
    )

    @Test
    fun `creating the invite on entry shows its code and expiry`() {
        val state = viewModel().uiState.value

        assertEquals("ABCDEFGH2345", state.code)
        assertEquals(repository.created.single().expiresAt, state.expiresAt)
        assertEquals("l1", repository.created.single().listId)
        assertFalse(state.isLoading)
        assertNull(state.message)
    }

    @Test
    fun `the code is displayed in groups of four and shared with a ready made message`() {
        assertEquals("ABCD-EFGH-2345", displayCode("ABCDEFGH2345"))
        assertEquals(
            "Join my list in Libros Leidos with the code ABCD-EFGH-2345",
            shareText("ABCDEFGH2345")
        )
    }

    @Test
    fun `being offline shows the connection message and retry creates the invite`() {
        repository.failure = NeedsConnectionException()
        val vm = viewModel()
        assertEquals(ListsMessages.NEEDS_CONNECTION, vm.uiState.value.message)
        assertNull(vm.uiState.value.code)
        assertFalse(vm.uiState.value.isLoading)

        repository.failure = null
        vm.onRetry()

        assertEquals("ABCDEFGH2345", vm.uiState.value.code)
        assertNull(vm.uiState.value.message)
    }

    @Test
    fun `any other failure shows the generic message instead of crashing`() {
        repository.failure = IllegalStateException("boom")

        assertEquals(ListsMessages.GENERIC_ERROR, viewModel().uiState.value.message)
    }
}

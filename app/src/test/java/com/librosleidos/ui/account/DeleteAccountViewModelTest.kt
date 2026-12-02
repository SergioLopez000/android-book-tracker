package com.librosleidos.ui.account

import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.usecase.DeleteAccountResult
import com.librosleidos.ui.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Spec account-deletion "Deletion Entry Point With Confirmation" and "Failure Handling". */
class DeleteAccountViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var calls = 0

    private fun viewModel(result: () -> DeleteAccountResult) = DeleteAccountViewModel {
        calls++
        result()
    }

    private fun DeleteAccountViewModel.confirmAndDelete(): DeleteAccountUiState {
        onConfirmationChanged(DeleteAccountMessages.CONFIRM_WORD)
        onDelete()
        return uiState.value
    }

    @Test
    fun `nothing is deleted until the confirmation word is typed`() {
        val viewModel = viewModel { DeleteAccountResult.Done }

        viewModel.onConfirmationChanged("delet")
        viewModel.onDelete()

        assertFalse(viewModel.uiState.value.canDelete)
        assertEquals(0, calls)
    }

    @Test
    fun `typing the confirmation word enables deletion, ignoring surrounding spaces`() {
        val viewModel = viewModel { DeleteAccountResult.Done }

        viewModel.onConfirmationChanged(" ${DeleteAccountMessages.CONFIRM_WORD} ")

        assertTrue(viewModel.uiState.value.canDelete)
    }

    @Test
    fun `a completed deletion is reported so the app can return to sign-in`() {
        val state = viewModel { DeleteAccountResult.Done }.confirmAndDelete()

        assertTrue(state.deleted)
        assertFalse(state.isDeleting)
        assertNull(state.message)
    }

    @Test
    fun `a declined reauthentication says nothing was deleted`() {
        val state = viewModel { DeleteAccountResult.ReauthenticationDeclined }.confirmAndDelete()

        assertEquals(DeleteAccountMessages.REAUTH_DECLINED, state.message)
        assertFalse(state.deleted)
    }

    @Test
    fun `a failed reauthentication has its own message`() {
        val state = viewModel {
            DeleteAccountResult.ReauthenticationFailed(AuthFailure.InvalidCredentials)
        }.confirmAndDelete()

        assertEquals(DeleteAccountMessages.REAUTH_FAILED, state.message)
    }

    @Test
    fun `being offline says deletion needs a connection`() {
        val state = viewModel { DeleteAccountResult.NeedsConnection }.confirmAndDelete()

        assertEquals(DeleteAccountMessages.NEEDS_CONNECTION, state.message)
    }

    @Test
    fun `a failed step says it can be retried`() {
        val state = viewModel { DeleteAccountResult.Failed(java.io.IOException("x")) }
            .confirmAndDelete()

        assertEquals(DeleteAccountMessages.FAILED, state.message)
    }

    @Test
    fun `a failure keeps the confirmation so retrying is one tap`() {
        val viewModel = viewModel { DeleteAccountResult.Failed(java.io.IOException("x")) }
        viewModel.confirmAndDelete()

        viewModel.onDelete()

        assertEquals(2, calls)
        assertTrue(viewModel.uiState.value.canDelete)
    }

    @Test
    fun `editing the confirmation clears the message`() {
        val viewModel = viewModel { DeleteAccountResult.NeedsConnection }
        viewModel.confirmAndDelete()

        viewModel.onConfirmationChanged("")

        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `progress is shown while deleting and a second tap is ignored`() {
        val gate = CompletableDeferred<DeleteAccountResult>()
        val viewModel = DeleteAccountViewModel {
            calls++
            gate.await()
        }
        viewModel.onConfirmationChanged(DeleteAccountMessages.CONFIRM_WORD)

        viewModel.onDelete()
        viewModel.onDelete()

        assertTrue(viewModel.uiState.value.isDeleting)
        assertEquals(1, calls)
        gate.complete(DeleteAccountResult.Done)
        assertFalse(viewModel.uiState.value.isDeleting)
    }

    @Test
    fun `an unexpected error shows the failure message instead of crashing`() {
        val viewModel = DeleteAccountViewModel { error("boom") }

        val state = viewModel.confirmAndDelete()

        assertEquals(DeleteAccountMessages.FAILED, state.message)
        assertFalse(state.isDeleting)
    }
}

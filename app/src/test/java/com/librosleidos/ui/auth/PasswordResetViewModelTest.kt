package com.librosleidos.ui.auth

import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult
import com.librosleidos.ui.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * [PasswordResetViewModel] against a fake gateway (spec user-auth: Password
 * Reset; design P6: the confirmation never reveals whether an account exists).
 */
class PasswordResetViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val gateway = FakeAuthGateway()

    private fun viewModel(initialEmail: String = "") = PasswordResetViewModel(gateway, initialEmail)

    @Test
    fun initialEmail_isPrefilled() {
        assertEquals("ana@example.com", viewModel("ana@example.com").uiState.value.email)
    }

    @Test
    fun validEmail_sendsTheResetAndConfirms() {
        val viewModel = viewModel()
        viewModel.onEmailChanged("ana@example.com")

        viewModel.onSendRequested()

        assertEquals(listOf("reset:ana@example.com"), gateway.calls)
        assertEquals(PasswordResetStatus.SENT, viewModel.uiState.value.status)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun unknownEmail_showsTheSameConfirmationAsAKnownOne() {
        gateway.result = AuthResult.Failure(AuthFailure.UserNotFound)
        val viewModel = viewModel("ghost@example.com")

        viewModel.onSendRequested()

        assertEquals(PasswordResetStatus.SENT, viewModel.uiState.value.status)
    }

    @Test
    fun malformedOrEmptyEmail_isRejectedWithoutACall() {
        val viewModel = viewModel("not-an-email")
        viewModel.onSendRequested()
        assertEquals(PasswordResetStatus.INVALID_EMAIL, viewModel.uiState.value.status)

        viewModel.onEmailChanged("")
        viewModel.onSendRequested()
        assertEquals(PasswordResetStatus.INVALID_EMAIL, viewModel.uiState.value.status)

        assertTrue(gateway.calls.isEmpty())
    }

    @Test
    fun networkFailure_keepsTheScreenWithAnError() {
        gateway.result = AuthResult.Failure(AuthFailure.Network)
        val viewModel = viewModel("ana@example.com")

        viewModel.onSendRequested()

        assertEquals(PasswordResetStatus.NETWORK, viewModel.uiState.value.status)
        assertEquals("ana@example.com", viewModel.uiState.value.email)
    }

    @Test
    fun unexpectedFailure_showsAGenericError() {
        gateway.result = AuthResult.Failure(AuthFailure.Unknown)
        val viewModel = viewModel("ana@example.com")

        viewModel.onSendRequested()

        assertEquals(PasswordResetStatus.FAILED, viewModel.uiState.value.status)
    }

    @Test
    fun editingTheEmail_clearsTheStatus() {
        val viewModel = viewModel("ana@example.com")
        viewModel.onSendRequested()

        viewModel.onEmailChanged("other@example.com")

        assertNull(viewModel.uiState.value.status)
    }

    @Test
    fun secondRequestWhileLoading_isIgnored() {
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        val viewModel = viewModel("ana@example.com")

        viewModel.onSendRequested()
        assertTrue(viewModel.uiState.value.isLoading)
        viewModel.onSendRequested()
        gate.complete(Unit)

        assertEquals(1, gateway.calls.size)
        assertFalse(viewModel.uiState.value.isLoading)
    }
}

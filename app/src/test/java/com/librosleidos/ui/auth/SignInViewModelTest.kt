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
 * [SignInViewModel] against a fake gateway (spec user-auth: Email and Password
 * Sign-In, Google Sign-In).
 */
class SignInViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val gateway = FakeAuthGateway()
    private val viewModel = SignInViewModel(gateway)

    private fun fill(email: String = "ana@example.com", password: String = "secret1") {
        viewModel.onEmailChanged(email)
        viewModel.onPasswordChanged(password)
    }

    @Test
    fun signIn_withValidCredentials_callsTheGatewayAndClearsLoading() {
        fill()

        viewModel.onSignInRequested()

        assertEquals(listOf("signIn:ana@example.com:secret1"), gateway.calls)
        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun signIn_withWrongPassword_showsOneMessageWithoutNamingTheField() {
        gateway.result = AuthResult.Failure(AuthFailure.InvalidCredentials)
        fill()

        viewModel.onSignInRequested()

        assertEquals(SignInError.INVALID_CREDENTIALS, viewModel.uiState.value.error)
    }

    @Test
    fun signIn_withUnknownEmail_showsTheSameMessageAsAWrongPassword() {
        gateway.result = AuthResult.Failure(AuthFailure.UserNotFound)
        fill()

        viewModel.onSignInRequested()

        assertEquals(SignInError.INVALID_CREDENTIALS, viewModel.uiState.value.error)
    }

    @Test
    fun signIn_onNetworkFailure_showsTheNetworkMessage() {
        gateway.result = AuthResult.Failure(AuthFailure.Network)
        fill()

        viewModel.onSignInRequested()

        assertEquals(SignInError.NETWORK, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun signIn_onUnexpectedFailure_showsAGenericMessage() {
        gateway.result = AuthResult.Failure(AuthFailure.Unknown)
        fill()

        viewModel.onSignInRequested()

        assertEquals(SignInError.UNKNOWN, viewModel.uiState.value.error)
    }

    @Test
    fun signIn_withAnEmptyField_isBlockedWithoutACall() {
        fill(email = "", password = "secret1")
        viewModel.onSignInRequested()
        assertEquals(SignInError.EMPTY_FIELDS, viewModel.uiState.value.error)

        fill(email = "ana@example.com", password = "")
        viewModel.onSignInRequested()
        assertEquals(SignInError.EMPTY_FIELDS, viewModel.uiState.value.error)

        assertTrue(gateway.calls.isEmpty())
    }

    @Test
    fun signIn_withAMalformedEmail_isBlockedWithoutACall() {
        fill(email = "not-an-email")

        viewModel.onSignInRequested()

        assertEquals(SignInError.INVALID_EMAIL, viewModel.uiState.value.error)
        assertTrue(gateway.calls.isEmpty())
    }

    @Test
    fun editingAField_clearsTheError() {
        gateway.result = AuthResult.Failure(AuthFailure.Network)
        fill()
        viewModel.onSignInRequested()

        viewModel.onPasswordChanged("secret2")

        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun secondSubmitWhileLoading_isIgnored() {
        val gate = CompletableDeferred<Unit>()
        gateway.gate = gate
        fill()

        viewModel.onSignInRequested()
        assertTrue(viewModel.uiState.value.isLoading)
        viewModel.onSignInRequested()
        viewModel.onRegisterRequested()
        viewModel.onGoogleSignInRequested()
        gate.complete(Unit)

        assertEquals(listOf("signIn:ana@example.com:secret1"), gateway.calls)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun register_withValidCredentials_createsTheAccount() {
        fill(email = "new@example.com", password = "longenough")

        viewModel.onRegisterRequested()

        assertEquals(listOf("register:new@example.com:longenough"), gateway.calls)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun register_withAWeakPassword_showsTheWeakPasswordMessage() {
        gateway.result = AuthResult.Failure(AuthFailure.WeakPassword)
        fill(password = "123")

        viewModel.onRegisterRequested()

        assertEquals(SignInError.WEAK_PASSWORD, viewModel.uiState.value.error)
    }

    @Test
    fun register_withATakenEmail_showsTheEmailInUseMessage() {
        gateway.result = AuthResult.Failure(AuthFailure.EmailAlreadyInUse)
        fill()

        viewModel.onRegisterRequested()

        assertEquals(SignInError.EMAIL_IN_USE, viewModel.uiState.value.error)
    }

    @Test
    fun register_withAMalformedEmail_isBlockedWithoutACall() {
        fill(email = "nope")

        viewModel.onRegisterRequested()

        assertEquals(SignInError.INVALID_EMAIL, viewModel.uiState.value.error)
        assertTrue(gateway.calls.isEmpty())
    }

    @Test
    fun google_success_callsTheGatewayWithoutAnError() {
        viewModel.onGoogleSignInRequested()

        assertEquals(listOf("google"), gateway.calls)
        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun google_cancelledRepeatedly_neverShowsAnError() {
        gateway.result = AuthResult.Cancelled

        repeat(3) {
            viewModel.onGoogleSignInRequested()
            assertNull(viewModel.uiState.value.error)
            assertFalse(viewModel.uiState.value.isLoading)
        }
        assertEquals(3, gateway.calls.size)
    }

    @Test
    fun google_failure_showsAMessage() {
        gateway.result = AuthResult.Failure(AuthFailure.Unknown)

        viewModel.onGoogleSignInRequested()

        assertEquals(SignInError.UNKNOWN, viewModel.uiState.value.error)
    }
}

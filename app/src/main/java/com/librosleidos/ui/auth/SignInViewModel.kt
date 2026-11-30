package com.librosleidos.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.port.AuthGateway
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Sign-in screen logic (spec user-auth: Email and Password Sign-In, Google
 * Sign-In). A successful request needs no state change here: the auth gate
 * reacts to the gateway's auth state. Only one request runs at a time.
 */
class SignInViewModel(private val gateway: AuthGateway) : ViewModel() {

    private val _uiState = MutableStateFlow(SignInUiState())
    val uiState: StateFlow<SignInUiState> = _uiState.asStateFlow()

    fun onEmailChanged(email: String) = _uiState.update { it.copy(email = email, error = null) }

    fun onPasswordChanged(password: String) =
        _uiState.update { it.copy(password = password, error = null) }

    fun onSignInRequested() = submitCredentials(gateway::signInWithEmail)

    fun onRegisterRequested() = submitCredentials(gateway::register)

    fun onGoogleSignInRequested() = run { gateway.signInWithGoogle() }

    private fun submitCredentials(request: suspend (String, String) -> AuthResult) {
        val state = _uiState.value
        val error = when {
            state.email.isBlank() || state.password.isEmpty() -> SignInError.EMPTY_FIELDS
            !isWellFormedEmail(state.email) -> SignInError.INVALID_EMAIL
            else -> null
        }
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            return
        }
        run { request(state.email, state.password) }
    }

    private fun run(request: suspend () -> AuthResult) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = request()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    error = (result as? AuthResult.Failure)?.reason?.toSignInError()
                )
            }
        }
    }
}

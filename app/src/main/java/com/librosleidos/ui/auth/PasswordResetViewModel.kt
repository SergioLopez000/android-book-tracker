package com.librosleidos.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.port.AuthGateway
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the reset screen reports after a request. */
enum class PasswordResetStatus { SENT, INVALID_EMAIL, NETWORK, FAILED }

data class PasswordResetUiState(
    val email: String = "",
    val isLoading: Boolean = false,
    val status: PasswordResetStatus? = null
)

/**
 * Password reset logic (spec user-auth: Password Reset; design P6). The
 * confirmation is neutral: an unknown email gets the same [PasswordResetStatus.SENT]
 * as a known one, so the screen cannot be used to discover which emails have accounts.
 */
class PasswordResetViewModel(private val gateway: AuthGateway, initialEmail: String = "") :
    ViewModel() {

    private val _uiState = MutableStateFlow(PasswordResetUiState(email = initialEmail))
    val uiState: StateFlow<PasswordResetUiState> = _uiState.asStateFlow()

    fun onEmailChanged(email: String) = _uiState.update { it.copy(email = email, status = null) }

    fun onSendRequested() {
        val state = _uiState.value
        if (state.isLoading) return
        if (!isWellFormedEmail(state.email)) {
            _uiState.update { it.copy(status = PasswordResetStatus.INVALID_EMAIL) }
            return
        }
        _uiState.update { it.copy(isLoading = true, status = null) }
        viewModelScope.launch {
            val result = gateway.sendPasswordReset(state.email)
            _uiState.update { it.copy(isLoading = false, status = result.toStatus()) }
        }
    }

    private fun AuthResult.toStatus(): PasswordResetStatus = when (this) {
        AuthResult.Success, AuthResult.Cancelled -> PasswordResetStatus.SENT

        is AuthResult.Failure -> when (reason) {
            AuthFailure.UserNotFound -> PasswordResetStatus.SENT
            AuthFailure.Network -> PasswordResetStatus.NETWORK
            else -> PasswordResetStatus.FAILED
        }
    }
}

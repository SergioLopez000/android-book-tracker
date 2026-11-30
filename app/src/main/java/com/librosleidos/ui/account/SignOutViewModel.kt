package com.librosleidos.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.usecase.SignOutResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the sign-out action shows: the unsynced-writes warning, progress, or a failure. */
data class SignOutUiState(
    val isWorking: Boolean = false,
    val showWarning: Boolean = false,
    val failed: Boolean = false
)

/**
 * Sign-out logic (spec user-auth "Sign-Out Clears Local Cache"; design D6, P4).
 * A successful sign-out needs no state of its own: the auth state flips and the
 * navigation returns to the sign-in screen.
 */
class SignOutViewModel(private val signOut: suspend (confirmed: Boolean) -> SignOutResult) :
    ViewModel() {

    private val _uiState = MutableStateFlow(SignOutUiState())
    val uiState: StateFlow<SignOutUiState> = _uiState.asStateFlow()

    fun onSignOutRequested() = run(confirmed = false)

    fun onSignOutConfirmed() = run(confirmed = true)

    fun onSignOutCancelled() = _uiState.update { it.copy(showWarning = false) }

    private fun run(confirmed: Boolean) {
        if (_uiState.value.isWorking) return
        _uiState.value = SignOutUiState(isWorking = true)
        viewModelScope.launch {
            _uiState.value = when (signOut(confirmed)) {
                SignOutResult.Done -> SignOutUiState()
                SignOutResult.PendingWritesWouldBeLost -> SignOutUiState(showWarning = true)
                is SignOutResult.Failed -> SignOutUiState(failed = true)
            }
        }
    }
}

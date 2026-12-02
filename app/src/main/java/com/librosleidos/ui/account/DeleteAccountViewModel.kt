package com.librosleidos.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.usecase.DeleteAccountResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** User-facing texts of the account deletion screen (spec account-deletion "Failure Handling"). */
object DeleteAccountMessages {
    /** The word the user types to confirm the irreversible deletion. */
    const val CONFIRM_WORD = "DELETE"

    const val WARNING = "This permanently deletes your account, your books, the invites you " +
        "created and your place in every shared list. Lists where you are the only member " +
        "are deleted too. This cannot be undone."
    const val REAUTH_DECLINED = "Deletion was cancelled. Nothing was deleted."
    const val REAUTH_FAILED = "We could not confirm it is you. Nothing was deleted."
    const val NEEDS_CONNECTION =
        "Deleting your account needs a connection. Your account was not deleted."
    const val FAILED = "Deletion could not be completed and some data may already be removed. " +
        "Try again to finish it."
}

/** State of the delete account screen: [deleted] is set once the account is gone. */
data class DeleteAccountUiState(
    val confirmation: String = "",
    val isDeleting: Boolean = false,
    val message: String? = null,
    val deleted: Boolean = false
) {
    val canDelete: Boolean get() = confirmation.trim() == DeleteAccountMessages.CONFIRM_WORD
}

/**
 * Account deletion logic (spec account-deletion "Deletion Entry Point With Confirmation"). Deleting needs
 * the confirmation word; each non-success [DeleteAccountResult] shows its own message and keeps the
 * confirmation, so a retry is one tap. A completed deletion flips the auth state, which returns the app to
 * the sign-in screen.
 */
class DeleteAccountViewModel(private val deleteAccount: suspend () -> DeleteAccountResult) :
    ViewModel() {

    private val _uiState = MutableStateFlow(DeleteAccountUiState())
    val uiState: StateFlow<DeleteAccountUiState> = _uiState.asStateFlow()

    fun onConfirmationChanged(text: String) = _uiState.update {
        it.copy(confirmation = text, message = null)
    }

    fun onDelete() {
        val current = _uiState.value
        if (!current.canDelete || current.isDeleting) return
        _uiState.update { it.copy(isDeleting = true, message = null) }
        viewModelScope.launch {
            val result = try {
                deleteAccount()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
                DeleteAccountResult.Failed(failure)
            }
            _uiState.update {
                it.copy(
                    isDeleting = false,
                    message = messageFor(result),
                    deleted = result == DeleteAccountResult.Done
                )
            }
        }
    }

    private fun messageFor(result: DeleteAccountResult): String? = when (result) {
        DeleteAccountResult.Done -> null
        DeleteAccountResult.ReauthenticationDeclined -> DeleteAccountMessages.REAUTH_DECLINED
        is DeleteAccountResult.ReauthenticationFailed -> DeleteAccountMessages.REAUTH_FAILED
        DeleteAccountResult.NeedsConnection -> DeleteAccountMessages.NEEDS_CONNECTION
        is DeleteAccountResult.Failed -> DeleteAccountMessages.FAILED
    }
}

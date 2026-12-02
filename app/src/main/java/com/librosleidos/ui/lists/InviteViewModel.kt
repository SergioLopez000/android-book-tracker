package com.librosleidos.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.data.firebase.NeedsConnectionException
import com.librosleidos.domain.usecase.CreateInviteUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Issues an invite for [listId] on entry (spec shared-book-lists "Invite Codes"). Copying and sharing are
 * screen concerns, so this holds no Android types. Failures never crash: offline shows
 * [ListsMessages.NEEDS_CONNECTION], anything else [ListsMessages.GENERIC_ERROR], and [onRetry] tries again.
 */
class InviteViewModel(private val listId: String, private val createInvite: CreateInviteUseCase) :
    ViewModel() {

    private val _uiState = MutableStateFlow(InviteUiState())
    val uiState: StateFlow<InviteUiState> = _uiState.asStateFlow()

    init {
        issue()
    }

    fun onRetry() = issue()

    private fun issue() {
        _uiState.value = InviteUiState()
        viewModelScope.launch {
            try {
                val invite = createInvite(listId)
                _uiState.value =
                    InviteUiState(
                        code = invite.code,
                        expiresAt = invite.expiresAt,
                        isLoading = false
                    )
            } catch (_: NeedsConnectionException) {
                fail(ListsMessages.NEEDS_CONNECTION)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") _: Exception) {
                fail(ListsMessages.GENERIC_ERROR)
            }
        }
    }

    private fun fail(message: String) {
        _uiState.value = InviteUiState(isLoading = false, message = message)
    }
}

private object CodeFormat {
    const val GROUP = 4
}

/** `ABCDEFGH2345` as `ABCD-EFGH-2345`; joining accepts the dashes. */
fun displayCode(code: String): String = code.chunked(CodeFormat.GROUP).joinToString("-")

/** The text handed to the share sheet. */
fun shareText(code: String): String =
    "Join my list in Libros Leidos with the code ${displayCode(code)}"

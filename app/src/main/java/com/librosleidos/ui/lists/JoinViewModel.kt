package com.librosleidos.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.data.firebase.NeedsConnectionException
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.JoinResult
import com.librosleidos.domain.usecase.JoinListUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Joins a list from a typed code (spec shared-book-lists "Invite Codes"). [JoinListUseCase] normalizes and
 * validates the code; each failed [JoinResult] shows its own message, and already being a member counts as a
 * success. Unexpected errors show [ListsMessages.GENERIC_ERROR] instead of crashing.
 */
class JoinViewModel(
    private val join: JoinListUseCase,
    private val currentMember: suspend () -> Member
) : ViewModel() {

    private val _uiState = MutableStateFlow(JoinUiState())
    val uiState: StateFlow<JoinUiState> = _uiState.asStateFlow()

    fun onCodeChanged(code: String) = _uiState.update { it.copy(code = code, message = null) }

    fun onJoin() {
        if (_uiState.value.isJoining) return
        _uiState.update { it.copy(isJoining = true, message = null) }
        viewModelScope.launch {
            val state = try {
                reduce(join(_uiState.value.code, currentMember()))
            } catch (_: NeedsConnectionException) {
                failed(ListsMessages.JOIN_NEEDS_CONNECTION)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") _: Exception) {
                failed(ListsMessages.GENERIC_ERROR)
            }
            _uiState.update { state(it) }
        }
    }

    private fun reduce(result: JoinResult): (JoinUiState) -> JoinUiState = when (result) {
        is JoinResult.Joined -> joined(result.listId)
        is JoinResult.AlreadyMember -> joined(result.listId)
        JoinResult.MalformedCode -> failed(ListsMessages.INVITE_MALFORMED)
        JoinResult.UnknownCode -> failed(ListsMessages.INVITE_UNKNOWN)
        JoinResult.Expired -> failed(ListsMessages.INVITE_EXPIRED)
        JoinResult.Exhausted -> failed(ListsMessages.INVITE_EXHAUSTED)
        JoinResult.NoLongerValid -> failed(ListsMessages.INVITE_NO_LONGER_VALID)
        JoinResult.NeedsConnection -> failed(ListsMessages.JOIN_NEEDS_CONNECTION)
    }

    private fun joined(listId: String): (JoinUiState) -> JoinUiState =
        { it.copy(isJoining = false, joinedListId = listId) }

    private fun failed(message: String): (JoinUiState) -> JoinUiState =
        { it.copy(isJoining = false, message = message) }
}

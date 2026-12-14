package com.librosleidos.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.data.firebase.NeedsConnectionException
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.SharedListRepository
import com.librosleidos.domain.usecase.CreateListOutcome
import com.librosleidos.domain.usecase.CreateListRejection
import com.librosleidos.domain.usecase.CreateListUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Runs [block], turning a missing connection into the offline message; other failures propagate. */
internal suspend fun runOnline(onOffline: () -> Unit, block: suspend () -> Unit) {
    try {
        block()
    } catch (_: NeedsConnectionException) {
        onOffline()
    }
}

/** Lists screen: spec shared-book-lists "Create List", "Equal Members", "Delete List" and offline behavior. */
class ListsViewModel(
    private val repository: SharedListRepository,
    private val createList: CreateListUseCase,
    private val currentMember: suspend () -> Member
) : ViewModel() {

    private val _uiState = MutableStateFlow(ListsUiState())
    val uiState: StateFlow<ListsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeLists().collect { lists ->
                _uiState.update { it.copy(lists = lists, isLoading = false) }
            }
        }
    }

    /** Opens the create dialog with [kind] preselected (the library section visited last). */
    fun onCreateRequested(kind: ListKind = ListKind.BOOKS) = _uiState.update {
        it.copy(showCreateDialog = true, createError = null, message = null, createKind = kind)
    }

    fun onCreateKindSelected(kind: ListKind) = _uiState.update { it.copy(createKind = kind) }

    fun onCreateDismissed() = _uiState.update {
        it.copy(showCreateDialog = false, createError = null)
    }

    fun onCreateConfirmed(name: String) {
        viewModelScope.launch {
            runOnline(onOffline = ::showOffline) {
                when (val outcome = createList(name, _uiState.value.createKind, currentMember())) {
                    is CreateListOutcome.Created -> _uiState.update {
                        it.copy(showCreateDialog = false, createError = null)
                    }

                    is CreateListOutcome.Rejected -> _uiState.update {
                        it.copy(createError = messageFor(outcome.reason))
                    }
                }
            }
        }
    }

    fun onDeleteRequested(id: String) = _uiState.update {
        it.copy(pendingDeleteId = id, message = null)
    }

    fun onDeleteCancelled() = _uiState.update { it.copy(pendingDeleteId = null) }

    fun onDeleteConfirmed() {
        val id = _uiState.value.pendingDeleteId ?: return
        _uiState.update { it.copy(pendingDeleteId = null) }
        viewModelScope.launch { runOnline(onOffline = ::showOffline) { repository.deleteList(id) } }
    }

    private fun showOffline() = _uiState.update {
        it.copy(showCreateDialog = false, message = ListsMessages.NEEDS_CONNECTION)
    }

    private fun messageFor(reason: CreateListRejection): String = when (reason) {
        CreateListRejection.BLANK_NAME -> "A list needs a name."
        CreateListRejection.NAME_TOO_LONG -> "The name can have at most 100 characters."
    }
}

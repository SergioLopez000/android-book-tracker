package com.librosleidos.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.port.SharedListRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** What the `lists/{listId}` destination knows about the list's kind (movies-section design D15). */
sealed interface ListKindState {
    /** The lists flow has not emitted yet. */
    data object Loading : ListKindState

    /** The list is not among the user's lists, or the lists could not be read. */
    data object Unavailable : ListKindState

    data class Known(val kind: ListKind) : ListKindState
}

/**
 * Resolves the kind of one list from `observeLists()`: the join flow only knows the list id (design D15).
 * The first emission decides; once known the kind stays, so leaving the list never flashes "not available".
 */
class ListKindViewModel(private val listId: String, repository: SharedListRepository) :
    ViewModel() {

    private val _state = MutableStateFlow<ListKindState>(ListKindState.Loading)
    val state: StateFlow<ListKindState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeLists()
                .catch { _state.compareAndSet(ListKindState.Loading, ListKindState.Unavailable) }
                .collect { lists ->
                    val list = lists.find { it.id == listId }
                    if (list != null) {
                        _state.value = ListKindState.Known(list.kind)
                    } else {
                        _state.compareAndSet(ListKindState.Loading, ListKindState.Unavailable)
                    }
                }
        }
    }
}

package com.librosleidos.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.data.firebase.NeedsConnectionException
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.searchEntries
import com.librosleidos.domain.port.EntryRepository
import com.librosleidos.domain.port.SharedListRepository
import com.librosleidos.domain.usecase.LeaveOrRemoveMemberUseCase
import com.librosleidos.ui.list.SearchUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One list of [T] entries (books or movies, movies-section design D15): members, shared entries and the copy
 * of personal entries into it. Spec shared-book-lists "Equal Members", "Books Are Copies", "Movies Are
 * Copies", "Remove Member". A copy keeps the entry id and carries nothing about who
 * added it (design D12); later edits on either side never touch the other.
 *
 * Failures never crash: a missing connection shows [ListsMessages.NEEDS_CONNECTION], anything else
 * [ListsMessages.GENERIC_ERROR]. The screen is left only after the user's own removal, never because the
 * observed lists are empty (a cold cache can emit an empty list before the real one).
 *
 * List search (design D10, spec "Search a List's Books"): [searchState] is a plain `MutableStateFlow` the
 * top-bar field reads directly; its query narrows the observed list entries with `searchEntries` (order kept),
 * never the personal entries of the copy picker.
 */
class ListDetailViewModel<T : LoggedEntry>(
    private val listId: String,
    private val repository: SharedListRepository,
    private val listEntries: EntryRepository<T>,
    private val personalEntries: EntryRepository<T>,
    private val leaveOrRemove: LeaveOrRemoveMemberUseCase,
    private val currentMember: suspend () -> Member
) : ViewModel() {

    private val _uiState = MutableStateFlow(ListDetailUiState<T>())
    val uiState: StateFlow<ListDetailUiState<T>> = _uiState.asStateFlow()

    private val allEntries = MutableStateFlow<List<T>>(emptyList())
    private val search = MutableStateFlow(SearchUiState())

    /** The list's top-bar search: open or not, and the typed query. */
    val searchState: StateFlow<SearchUiState> = search.asStateFlow()

    init {
        viewModelScope.launch {
            combine(allEntries, search) { entries, current -> entries to current.query }
                .collect { (entries, query) ->
                    _uiState.update {
                        it.copy(
                            entries = searchEntries(entries, query),
                            isSearchActive = query.isNotBlank()
                        )
                    }
                }
        }
        observe(repository.observeLists()) { lists ->
            val list = lists.find { it.id == listId }
            _uiState.update { it.copy(name = list?.name ?: it.name) }
        }
        observe(listEntries.observe(BookSort.DATE_FINISHED_DESC, null, null)) { entries ->
            allEntries.value = entries
        }
        observe(personalEntries.observe(BookSort.DATE_FINISHED_DESC, null, null)) { entries ->
            _uiState.update { it.copy(personalEntries = entries) }
        }
        guarded {
            _uiState.update { it.copy(selfUid = currentMember().uid) }
            loadMembers()
        }
    }

    fun onRemoveMember(uid: String) = guarded {
        _uiState.update { it.copy(message = null) }
        leaveOrRemove(listId, uid)
        if (uid == _uiState.value.selfUid) {
            _uiState.update { it.copy(left = true) }
        } else {
            loadMembers()
        }
    }

    fun onSearchOpened() {
        search.value = search.value.copy(isOpen = true)
    }

    fun onSearchQueryChanged(query: String) {
        search.value = search.value.copy(query = query)
    }

    /** Closes the search and clears its query, so every list entry shows again. */
    fun onSearchClosed() {
        search.value = SearchUiState()
    }

    fun onCopyRequested() = _uiState.update { it.copy(showCopyPicker = true) }

    fun onCopyDismissed() = _uiState.update { it.copy(showCopyPicker = false) }

    /** Copies only a finished entry: a stale or wishlist id copies nothing (want-to-read D15, S10). */
    fun onCopyEntry(entryId: String) = guarded {
        personalEntries.findById(entryId)
            ?.takeIf { it.status == EntryStatus.FINISHED }
            ?.let { listEntries.save(it) }
        _uiState.update { it.copy(showCopyPicker = false) }
    }

    private fun <T> observe(flow: Flow<T>, onEach: (T) -> Unit) {
        viewModelScope.launch {
            flow.catch { _uiState.update { it.copy(message = ListsMessages.GENERIC_ERROR) } }
                .collect { onEach(it) }
        }
    }

    private fun guarded(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (_: NeedsConnectionException) {
                _uiState.update { it.copy(message = ListsMessages.NEEDS_CONNECTION) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") _: Exception) {
                _uiState.update { it.copy(message = ListsMessages.GENERIC_ERROR) }
            }
        }
    }

    private suspend fun loadMembers() {
        val members = repository.members(listId)
        _uiState.update { it.copy(members = members) }
    }
}

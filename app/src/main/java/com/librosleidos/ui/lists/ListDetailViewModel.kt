package com.librosleidos.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.data.firebase.NeedsConnectionException
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.BookRepository
import com.librosleidos.domain.port.SharedListRepository
import com.librosleidos.domain.usecase.LeaveOrRemoveMemberUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One list: members, shared books and the copy of personal books into it. Spec shared-book-lists "Equal
 * Members", "Books Are Copies", "Remove Member". A copy keeps the book id and carries nothing about who
 * added it (design D12); later edits on either side never touch the other.
 *
 * Failures never crash: a missing connection shows [ListsMessages.NEEDS_CONNECTION], anything else
 * [ListsMessages.GENERIC_ERROR]. The screen is left only after the user's own removal, never because the
 * observed lists are empty (a cold cache can emit an empty list before the real one).
 */
class ListDetailViewModel(
    private val listId: String,
    private val repository: SharedListRepository,
    private val listBooks: BookRepository,
    private val personalBooks: BookRepository,
    private val leaveOrRemove: LeaveOrRemoveMemberUseCase,
    private val currentMember: suspend () -> Member
) : ViewModel() {

    private val _uiState = MutableStateFlow(ListDetailUiState())
    val uiState: StateFlow<ListDetailUiState> = _uiState.asStateFlow()

    init {
        observe(repository.observeLists()) { lists ->
            val list = lists.find { it.id == listId }
            _uiState.update { it.copy(name = list?.name ?: it.name) }
        }
        observe(listBooks.observeBooks(BookSort.DATE_FINISHED_DESC, null, null)) { books ->
            _uiState.update { it.copy(books = books) }
        }
        observe(personalBooks.observeBooks(BookSort.DATE_FINISHED_DESC, null, null)) { books ->
            _uiState.update { it.copy(personalBooks = books) }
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

    fun onCopyRequested() = _uiState.update { it.copy(showCopyPicker = true) }

    fun onCopyDismissed() = _uiState.update { it.copy(showCopyPicker = false) }

    fun onCopyBook(bookId: String) = guarded {
        personalBooks.findById(bookId)?.let { listBooks.save(it) }
        _uiState.update { it.copy(showCopyPicker = false) }
    }

    private fun <T> observe(flow: Flow<T>, onEach: (T) -> Unit) {
        viewModelScope.launch {
            flow.catch { showMessage(ListsMessages.GENERIC_ERROR) }.collect { onEach(it) }
        }
    }

    private fun guarded(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (_: NeedsConnectionException) {
                showMessage(ListsMessages.NEEDS_CONNECTION)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") _: Exception) {
                showMessage(ListsMessages.GENERIC_ERROR)
            }
        }
    }

    private suspend fun loadMembers() {
        val members = repository.members(listId)
        _uiState.update { it.copy(members = members) }
    }

    private fun showMessage(message: String) = _uiState.update { it.copy(message = message) }
}

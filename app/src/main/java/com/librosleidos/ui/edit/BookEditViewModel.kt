package com.librosleidos.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookMetadata
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.usecase.GetBookByIdUseCase
import com.librosleidos.domain.usecase.SaveBookOutcome
import com.librosleidos.domain.usecase.SaveBookRejection
import com.librosleidos.domain.usecase.SaveBookRequest
import com.librosleidos.domain.usecase.SaveBookUseCase
import com.librosleidos.domain.usecase.SearchBookMetadataUseCase
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One-shot events (design D7: "one-shot nav/snackbar via
 * `Channel().receiveAsFlow()`"). [SaveCompleted] is genuinely single-fire —
 * unlike PR5's delete-confirmation dialog (persistent, assertable state kept
 * in [BookEditUiState] via `search`/`fieldErrors`), a completed save should
 * fire navigation exactly once and never replay on recomposition.
 */
sealed interface BookEditEffect {
    data object SaveCompleted : BookEditEffect
}

/**
 * Task 6.2 (design: Data Flow — `BookEditRoute → BookEditViewModel →
 * SearchBookMetadataUseCase → BookMetadataSource`, `pick result → fields
 * prefill (still editable) → SaveBookUseCase → BookRepository`). Spec:
 * "Autofill Editable Fields", "Add Book via Metadata Lookup", book-entry
 * "Validate 1–10 Rating" and "Optional Rating" (design D2), "Edit Existing
 * Book".
 *
 * [SearchState.Unavailable] is part of the design's literal type shape but
 * is not reachable through this ViewModel today:
 * [SearchBookMetadataUseCase] already collapses a source failure to an
 * empty result (Phase 2/4 design decision), so a network failure and a
 * genuine no-match both surface here as `SearchState.Results(emptyList())`.
 * This is a known simplification carried up from the use-case boundary, not
 * a bug introduced in this screen — flagged per the spec's "Graceful
 * Degradation" requirement, whose two scenarios ("No results from either
 * source" vs. "Network failure during lookup") call for distinguishable
 * messaging that the current use-case contract cannot provide.
 *
 * want-to-read design D11, D12 (spec book-entry "Book Status", "Choose Date
 * Finished", "Mark a Book as Read", "Move a Book Back to Want to Read"):
 * [statusEditable] shows the status control; a new book starts with
 * [initialStatus], read with today from [clock] or want to read without a
 * date. A loaded want-to-read book opens without a date unless [markFinished],
 * which opens it as read with today, no rating and an empty comment.
 */
@Suppress("LongParameterList")
class BookEditViewModel(
    private val saveBook: SaveBookUseCase,
    private val searchMetadata: SearchBookMetadataUseCase,
    private val getBookById: GetBookByIdUseCase,
    bookId: String? = null,
    statusEditable: Boolean = false,
    initialStatus: EntryStatus = EntryStatus.FINISHED,
    private val markFinished: Boolean = false,
    private val clock: Clock = Clock.systemDefaultZone()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BookEditUiState(
            id = bookId,
            status = initialStatus,
            dateFinished = LocalDate.now(clock).takeIf { initialStatus == EntryStatus.FINISHED },
            statusEditable = statusEditable
        )
    )
    val uiState: StateFlow<BookEditUiState> = _uiState.asStateFlow()

    private val _effects = Channel<BookEditEffect>(Channel.BUFFERED)
    val effects: Flow<BookEditEffect> = _effects.receiveAsFlow()

    init {
        if (bookId != null) {
            viewModelScope.launch {
                val book = getBookById(bookId)
                if (book == null) {
                    _uiState.update { it.copy(notFound = true) }
                    return@launch
                }
                _uiState.update { loaded(it, book) }
            }
        }
    }

    private fun loaded(state: BookEditUiState, book: Book): BookEditUiState {
        val form = state.copy(
            id = book.id,
            title = book.title,
            author = book.author,
            coverUrl = book.coverUrl,
            rating = book.rating?.value,
            review = book.review,
            dateFinished = book.dateFinished,
            status = book.status,
            loadedStatus = book.status,
            addedAt = book.addedAt
        )
        return if (markFinished) asRead(form) else form
    }

    /** "Read" keeps a draft date; a want-to-read book has none, so it gets today (D12). */
    private fun asRead(state: BookEditUiState): BookEditUiState = state.copy(
        status = EntryStatus.FINISHED,
        dateFinished =
            state.dateFinished ?: LocalDate.now(clock)
    )

    fun onStatusChanged(status: EntryStatus) {
        _uiState.update {
            when (status) {
                EntryStatus.FINISHED -> asRead(it)
                EntryStatus.WISHLIST -> it.copy(status = EntryStatus.WISHLIST)
            }
        }
    }

    fun onTitleChanged(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    fun onAuthorChanged(author: String) {
        _uiState.update { it.copy(author = author) }
    }

    fun onRatingChanged(rating: Int?) {
        _uiState.update { it.copy(rating = rating) }
    }

    fun onReviewChanged(review: String) {
        _uiState.update { it.copy(review = review) }
    }

    fun onDateFinishedChanged(dateFinished: LocalDate) {
        _uiState.update { it.copy(dateFinished = dateFinished) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onSearchRequested() {
        val query = _uiState.value.searchQuery
        _uiState.update { it.copy(search = SearchState.Loading) }
        viewModelScope.launch {
            val results = searchMetadata(query)
            _uiState.update { it.copy(search = SearchState.Results(results)) }
        }
    }

    fun onResultSelected(result: BookMetadata) {
        _uiState.update {
            it.copy(
                title = result.title,
                author = result.author,
                coverUrl = result.coverUrl,
                search = SearchState.Idle
            )
        }
    }

    fun onSaveRequested() {
        val current = _uiState.value
        if (current.notFound) return
        _uiState.update { it.copy(isSaving = true, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            val outcome = saveBook(saveRequestOf(current))
            when (outcome) {
                is SaveBookOutcome.Saved -> {
                    _uiState.update { it.copy(id = outcome.id, isSaving = false) }
                    _effects.send(BookEditEffect.SaveCompleted)
                }

                is SaveBookOutcome.Rejected -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        fieldErrors = mapOf(bookEditFieldError(outcome.reason))
                    )
                }
            }
        }
    }
}

/**
 * The save request of the form (want-to-read design D12): a want-to-read book drops the draft date,
 * rating and comment and sends the date added it loaded (null for a new one or a read book moved
 * back, so the server stamps it); a read book never sends a date added.
 */
private fun saveRequestOf(state: BookEditUiState): SaveBookRequest {
    val wishlist = state.status == EntryStatus.WISHLIST
    return SaveBookRequest(
        id = state.id,
        title = state.title,
        author = state.author,
        coverUrl = state.coverUrl,
        rating = if (wishlist) null else state.rating,
        review = if (wishlist) "" else state.review,
        dateFinished = if (wishlist) null else state.dateFinished,
        status = state.status,
        addedAt = if (wishlist) state.addedAt else null
    )
}

/** The form field and message of a save rejection (want-to-read design D13). */
internal fun bookEditFieldError(reason: SaveBookRejection): Pair<BookEditField, String> =
    when (reason) {
        SaveBookRejection.BLANK_TITLE -> BookEditField.TITLE to "Title is required."

        SaveBookRejection.INVALID_RATING ->
            BookEditField.RATING to "Rating must be a whole number from 1 to 10."

        SaveBookRejection.FUTURE_DATE_FINISHED ->
            BookEditField.DATE_FINISHED to "Date finished cannot be in the future."

        SaveBookRejection.MISSING_DATE_FINISHED ->
            BookEditField.DATE_FINISHED to "Date finished is required."

        SaveBookRejection.WISHLIST_HAS_FINISHED_FIELDS ->
            BookEditField.STATUS to "Want to read items cannot have a date, rating or comment."

        SaveBookRejection.WISHLIST_NOT_ALLOWED ->
            BookEditField.STATUS to "Lists only hold read books."
    }

package com.librosleidos.ui.edit

import com.librosleidos.domain.model.BookMetadata
import com.librosleidos.domain.model.EntryStatus
import java.time.Instant
import java.time.LocalDate

/**
 * Task 6.1 (design: UI State — `BookEditUiState(id, title, author, coverUrl,
 * rating, review, dateFinished, search, fieldErrors, isSaving)`). State
 * shape only, no logic — TDD-exempt scaffold.
 *
 * [searchQuery] is an addition beyond the design snippet: the metadata
 * search box needs its own editable text separate from the (possibly
 * already-prefilled) `title` field, so a user can search for one title
 * while still editing a different one.
 *
 * want-to-read design D12: [status] is the chosen status, [loadedStatus] the
 * stored one (null for a new book), [addedAt] the date added as loaded (sent
 * back only when a want-to-read book is saved as one). [dateFinished], [rating]
 * and [review] keep their draft values while "Want to read" is selected, so
 * selecting "Read" again restores them; [dateFinished] is null on a
 * want-to-read book until "Read" is selected. [statusEditable] shows the
 * status control (hidden until the personal forms are wired, slice 9).
 */
data class BookEditUiState(
    val id: String? = null,
    val title: String = "",
    val author: String = "",
    val coverUrl: String? = null,
    val rating: Int? = null,
    val review: String = "",
    val dateFinished: LocalDate? = LocalDate.now(),
    val searchQuery: String = "",
    val search: SearchState = SearchState.Idle,
    val fieldErrors: Map<BookEditField, String> = emptyMap(),
    val isSaving: Boolean = false,
    /** True when the requested book id does not exist (design D11): no form, no save. */
    val notFound: Boolean = false,
    val status: EntryStatus = EntryStatus.FINISHED,
    val loadedStatus: EntryStatus? = null,
    val addedAt: Instant? = null,
    val statusEditable: Boolean = false
) {
    /** A read book switched to "Want to read" loses its date, rating and comment on save (spec S6). */
    val statusWarningShown: Boolean
        get() = status == EntryStatus.WISHLIST && loadedStatus == EntryStatus.FINISHED
}

/**
 * Metadata lookup state (design: `book-metadata-lookup`). [Unavailable] is
 * part of the design's literal type shape but is not currently reachable
 * through [com.librosleidos.domain.usecase.SearchBookMetadataUseCase] — see
 * [BookEditViewModel]'s doc comment for why.
 */
sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Results(val results: List<BookMetadata>) : SearchState
    data object Unavailable : SearchState
}

/** Which entry-form field a [SaveBookRejection][com.librosleidos.domain.usecase.SaveBookRejection] maps to. */
enum class BookEditField { TITLE, RATING, DATE_FINISHED, STATUS }

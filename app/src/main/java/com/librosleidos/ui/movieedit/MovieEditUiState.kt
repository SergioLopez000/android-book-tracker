package com.librosleidos.ui.movieedit

import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MovieMetadata
import java.time.Instant
import java.time.LocalDate

/**
 * Movie form state (movies-section design D13). [year] is the raw text of
 * the year field (digits only, at most four; empty means no year).
 * [searchEnabled] is true only on the add screen with a lookup wired.
 *
 * want-to-read design D12: [status] is the chosen status, [loadedStatus] the
 * stored one (null for a new movie), [addedAt] the date added as loaded (sent
 * back only when a want-to-watch movie is saved as one). [dateWatched],
 * [rating] and [review] keep their draft values while "Want to watch" is
 * selected, so selecting "Watched" again restores them; [dateWatched] is null
 * on a want-to-watch movie until "Watched" is selected. [statusEditable] shows
 * the status control (hidden until the personal forms are wired, slice 9).
 */
data class MovieEditUiState(
    val id: String? = null,
    val title: String = "",
    val director: String = "",
    val year: String = "",
    val rating: Int? = null,
    val review: String = "",
    /** The poster kept with the movie; only an allowlisted URL, null for none. */
    val posterUrl: String? = null,
    val dateWatched: LocalDate?,
    val searchEnabled: Boolean = false,
    val searchQuery: String = "",
    val search: MovieSearchState = MovieSearchState.Idle,
    val fieldErrors: Map<MovieEditField, String> = emptyMap(),
    val isSaving: Boolean = false,
    /** True when the requested movie id does not exist: no form, no save. */
    val notFound: Boolean = false,
    val status: EntryStatus = EntryStatus.FINISHED,
    val loadedStatus: EntryStatus? = null,
    val addedAt: Instant? = null,
    val statusEditable: Boolean = false
) {
    /** A watched movie switched to "Want to watch" loses its date, rating and comment (spec S6). */
    val statusWarningShown: Boolean
        get() = status == EntryStatus.WISHLIST && loadedStatus == EntryStatus.FINISHED
}

/** Which movie-form field a [SaveMovieRejection][com.librosleidos.domain.usecase.SaveMovieRejection] maps to. */
enum class MovieEditField { TITLE, YEAR, RATING, DATE_WATCHED, STATUS }

/** Title lookup state (movie-entry "Movie Metadata Lookup"); an empty [Results] is "No matches". */
sealed interface MovieSearchState {
    data object Idle : MovieSearchState
    data object Loading : MovieSearchState
    data class Results(val results: List<MovieMetadata>) : MovieSearchState
    data object Unavailable : MovieSearchState
}

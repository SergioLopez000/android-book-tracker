package com.librosleidos.ui.movieedit

import com.librosleidos.domain.model.MovieMetadata
import java.time.LocalDate

/**
 * Movie form state (movies-section design D13). [year] is the raw text of
 * the year field (digits only, at most four; empty means no year).
 * [searchEnabled] is true only on the add screen with a lookup wired.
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
    val dateWatched: LocalDate,
    val searchEnabled: Boolean = false,
    val searchQuery: String = "",
    val search: MovieSearchState = MovieSearchState.Idle,
    val fieldErrors: Map<MovieEditField, String> = emptyMap(),
    val isSaving: Boolean = false,
    /** True when the requested movie id does not exist: no form, no save. */
    val notFound: Boolean = false
)

/** Which movie-form field a [SaveMovieRejection][com.librosleidos.domain.usecase.SaveMovieRejection] maps to. */
enum class MovieEditField { TITLE, YEAR, RATING, DATE_WATCHED, STATUS }

/** Title lookup state (movie-entry "Movie Metadata Lookup"); an empty [Results] is "No matches". */
sealed interface MovieSearchState {
    data object Idle : MovieSearchState
    data object Loading : MovieSearchState
    data class Results(val results: List<MovieMetadata>) : MovieSearchState
    data object Unavailable : MovieSearchState
}

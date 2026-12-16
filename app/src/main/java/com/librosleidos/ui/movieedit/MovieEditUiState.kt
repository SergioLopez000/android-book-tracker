package com.librosleidos.ui.movieedit

import java.time.LocalDate

/**
 * Movie form state (movies-section design D13). [year] is the raw text of
 * the year field (digits only, at most four; empty means no year). There is
 * no metadata search (S3).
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
    val fieldErrors: Map<MovieEditField, String> = emptyMap(),
    val isSaving: Boolean = false,
    /** True when the requested movie id does not exist: no form, no save. */
    val notFound: Boolean = false
)

/** Which movie-form field a [SaveMovieRejection][com.librosleidos.domain.usecase.SaveMovieRejection] maps to. */
enum class MovieEditField { TITLE, YEAR, RATING, DATE_WATCHED }

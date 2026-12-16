package com.librosleidos.domain.model

import java.time.LocalDate

/**
 * A persisted (or about-to-be-persisted) watched movie (movies-section design
 * D2). [posterUrl] is an optional TMDB poster URL (metadata-proxy D16).
 *
 * `id` is a client-generated, non-empty UUID string. [director] may be empty,
 * [year] and [posterUrl] are `null` when unset and [rating] is `null` when the movie is
 * unrated. Validation of raw form input lives in
 * [com.librosleidos.domain.usecase.SaveMovieUseCase].
 *
 * As a [LoggedEntry], [loggedOn] is [dateWatched] and [searchFields] are the
 * title and the director (the year and the review are never searched). Both
 * are body properties, so `equals` and `copy` cover only the stored fields.
 */
data class Movie(
    override val id: String,
    override val title: String,
    val director: String,
    val year: Int?,
    override val rating: Rating?,
    val review: String,
    val dateWatched: LocalDate,
    val posterUrl: String? = null
) : LoggedEntry {
    override val loggedOn: LocalDate get() = dateWatched
    override val searchFields: List<String> get() = listOf(title, director)
}

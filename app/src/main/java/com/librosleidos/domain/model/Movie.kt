package com.librosleidos.domain.model

import java.time.Instant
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
 *
 * want-to-read design D2: [status] and [addedAt] come last with defaults, so
 * existing constructors still build a finished movie. A finished movie has a
 * [dateWatched] and no [addedAt]; a wishlist movie has no date, no rating and
 * an empty review, and its [addedAt] may be `null` until the server stamps it.
 * A violation throws [IllegalArgumentException].
 */
data class Movie(
    override val id: String,
    override val title: String,
    val director: String,
    val year: Int?,
    override val rating: Rating?,
    val review: String,
    val dateWatched: LocalDate?,
    val posterUrl: String? = null,
    override val status: EntryStatus = EntryStatus.FINISHED,
    override val addedAt: Instant? = null
) : LoggedEntry {
    init {
        requireStatusInvariants(dateWatched, rating, review, status, addedAt)
    }

    override val loggedOn: LocalDate? get() = dateWatched
    override val searchFields: List<String> get() = listOf(title, director)
}

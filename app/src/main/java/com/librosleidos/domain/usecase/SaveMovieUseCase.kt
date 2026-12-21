package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.port.MovieRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * Validates and persists a new or edited movie (movies-section design D13).
 * Spec: movie-entry "Validate Movie Fields", "Add Movie Manually", "Edit
 * Existing Movie". Rejections are checked in the order title, year, status
 * rules, rating, date, like [SaveBookUseCase]; a rejected request persists
 * nothing.
 *
 * The title is required (trimmed only for the blank check, stored as typed);
 * the director may be empty; the year is optional and, when set, must be
 * from [MIN_YEAR] to the current year of [clock]; the rating is optional
 * 1..10; the date watched must not be after today in [clock]. The same title
 * may be saved more than once (re-watches). A new movie gets its id from
 * [newId]; an edit keeps the id it came with.
 *
 * want-to-read design D5 (spec movie-entry "Movie Status", shared-book-lists
 * "Only Finished Entries in Lists"): after the title and the year (validated
 * on both statuses), a WISHLIST request is rejected with
 * [SaveMovieRejection.WISHLIST_NOT_ALLOWED] when built with
 * `allowWishlist = false` (the list forms), then with
 * [SaveMovieRejection.WISHLIST_HAS_FINISHED_FIELDS] when it carries a date, a
 * rating or a non-blank comment; a FINISHED request without a date is
 * [SaveMovieRejection.MISSING_DATE_WATCHED]. A wishlist movie keeps its year,
 * poster and the request's `addedAt`; a watched one never keeps an `addedAt`.
 */
class SaveMovieUseCase(
    private val repository: MovieRepository,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val clock: Clock = Clock.systemDefaultZone(),
    private val allowWishlist: Boolean = true
) {

    suspend operator fun invoke(request: SaveMovieRequest): SaveMovieOutcome {
        val rejection = rejectionOf(request, LocalDate.now(clock))
        if (rejection != null) return SaveMovieOutcome.Rejected(rejection)

        val movie = Movie(
            id = request.id ?: newId(),
            title = request.title,
            director = request.director,
            year = request.year,
            rating = request.rating?.let(::Rating),
            review = normalizedReview(request.status, request.review),
            dateWatched = request.dateWatched,
            posterUrl = request.posterUrl,
            status = request.status,
            addedAt = normalizedAddedAt(request.status, request.addedAt)
        )
        repository.save(movie)
        return SaveMovieOutcome.Saved(movie.id)
    }

    private fun rejectionOf(request: SaveMovieRequest, today: LocalDate): SaveMovieRejection? {
        val date = request.dateWatched
        return when {
            request.title.isBlank() -> SaveMovieRejection.BLANK_TITLE

            request.year != null && request.year !in MIN_YEAR..today.year ->
                SaveMovieRejection.INVALID_YEAR

            request.status == EntryStatus.WISHLIST -> wishlistRejectionOf(request)

            request.rating != null && request.rating !in Rating.MIN..Rating.MAX ->
                SaveMovieRejection.INVALID_RATING

            date == null -> SaveMovieRejection.MISSING_DATE_WATCHED

            date.isAfter(today) -> SaveMovieRejection.FUTURE_DATE_WATCHED

            else -> null
        }
    }

    /** A wishlist request has no rating or date (checked here), so it never reaches those checks. */
    private fun wishlistRejectionOf(request: SaveMovieRequest): SaveMovieRejection? = when {
        !allowWishlist -> SaveMovieRejection.WISHLIST_NOT_ALLOWED

        hasFinishedFields(request.dateWatched, request.rating, request.review) ->
            SaveMovieRejection.WISHLIST_HAS_FINISHED_FIELDS

        else -> null
    }

    companion object {
        /** The earliest accepted release year (movie-entry "Validate Movie Fields"). */
        const val MIN_YEAR = 1888
    }
}

/**
 * Raw movie-form input for [SaveMovieUseCase]. `year` and `rating` are raw
 * `Int?`: `null` means unset, and an out-of-range value is rejected.
 * [status] is the closed [EntryStatus] enum (want-to-read D1, S2);
 * [dateWatched] is `null` only on a wishlist request; [addedAt] is system
 * metadata, never user input (D5).
 */
data class SaveMovieRequest(
    val id: String? = null,
    val title: String,
    val director: String = "",
    val year: Int? = null,
    val rating: Int? = null,
    val review: String = "",
    val dateWatched: LocalDate?,
    val posterUrl: String? = null,
    val status: EntryStatus = EntryStatus.FINISHED,
    val addedAt: Instant? = null
)

sealed interface SaveMovieOutcome {
    data class Saved(val id: String) : SaveMovieOutcome
    data class Rejected(val reason: SaveMovieRejection) : SaveMovieOutcome
}

enum class SaveMovieRejection {
    BLANK_TITLE,
    INVALID_YEAR,
    INVALID_RATING,
    FUTURE_DATE_WATCHED,
    MISSING_DATE_WATCHED,
    WISHLIST_HAS_FINISHED_FIELDS,
    WISHLIST_NOT_ALLOWED
}

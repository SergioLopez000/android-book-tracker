package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.port.MovieRepository
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

/**
 * Validates and persists a new or edited movie (movies-section design D13).
 * Spec: movie-entry "Validate Movie Fields", "Add Movie Manually", "Edit
 * Existing Movie". Rejections are checked in the order title, year, rating,
 * date, like [SaveBookUseCase]; a rejected request persists nothing.
 *
 * The title is required (trimmed only for the blank check, stored as typed);
 * the director may be empty; the year is optional and, when set, must be
 * from [MIN_YEAR] to the current year of [clock]; the rating is optional
 * 1..10; the date watched must not be after today in [clock]. The same title
 * may be saved more than once (re-watches). A new movie gets its id from
 * [newId]; an edit keeps the id it came with.
 */
class SaveMovieUseCase(
    private val repository: MovieRepository,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val clock: Clock = Clock.systemDefaultZone()
) {

    suspend operator fun invoke(request: SaveMovieRequest): SaveMovieOutcome {
        val today = LocalDate.now(clock)
        val rejection = when {
            request.title.isBlank() -> SaveMovieRejection.BLANK_TITLE

            request.year != null && request.year !in MIN_YEAR..today.year ->
                SaveMovieRejection.INVALID_YEAR

            request.rating != null && request.rating !in Rating.MIN..Rating.MAX ->
                SaveMovieRejection.INVALID_RATING

            request.dateWatched.isAfter(today) -> SaveMovieRejection.FUTURE_DATE_WATCHED

            else -> null
        }
        if (rejection != null) return SaveMovieOutcome.Rejected(rejection)

        val movie = Movie(
            id = request.id ?: newId(),
            title = request.title,
            director = request.director,
            year = request.year,
            rating = request.rating?.let(::Rating),
            review = request.review,
            dateWatched = request.dateWatched,
            posterUrl = request.posterUrl
        )
        repository.save(movie)
        return SaveMovieOutcome.Saved(movie.id)
    }

    companion object {
        /** The earliest accepted release year (movie-entry "Validate Movie Fields"). */
        const val MIN_YEAR = 1888
    }
}

/**
 * Raw movie-form input for [SaveMovieUseCase]. `year` and `rating` are raw
 * `Int?`: `null` means unset, and an out-of-range value is rejected.
 */
data class SaveMovieRequest(
    val id: String? = null,
    val title: String,
    val director: String = "",
    val year: Int? = null,
    val rating: Int? = null,
    val review: String = "",
    val dateWatched: LocalDate,
    val posterUrl: String? = null
)

sealed interface SaveMovieOutcome {
    data class Saved(val id: String) : SaveMovieOutcome
    data class Rejected(val reason: SaveMovieRejection) : SaveMovieOutcome
}

enum class SaveMovieRejection {
    BLANK_TITLE,
    INVALID_YEAR,
    INVALID_RATING,
    FUTURE_DATE_WATCHED
}

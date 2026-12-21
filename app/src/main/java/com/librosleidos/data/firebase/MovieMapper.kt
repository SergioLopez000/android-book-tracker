package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.LocalDate

/** The movie document field names, exactly the set the Firestore rules accept (`validMovie()`). */
private object MovieField {
    const val TITLE = "title"
    const val DIRECTOR = "director"
    const val YEAR = "year"
    const val RATING = "rating"
    const val REVIEW = "review"
    const val DATE_WATCHED = "dateWatchedEpochDay"
    const val POSTER_URL = "posterUrl"
    const val POSTER_URL_MAX_LENGTH = 300
    const val UPDATED_AT = "updatedAt"
}

fun Movie.toDto(): MovieDto = MovieDto(
    title = title,
    director = director,
    year = year?.toLong(),
    rating = rating?.value?.toLong(),
    review = review,
    // want-to-read slice 2a: only finished movies are encoded, exactly as before;
    // the wishlist shape (no date) is encoded in slice 4b.
    dateWatchedEpochDay = requireNotNull(dateWatched) {
        "Movie $id has no date watched"
    }.toEpochDay(),
    posterUrl = posterUrl
)

/** Throws [IllegalArgumentException] for a stored rating outside 1..10, so the repository skips it. */
fun MovieDto.toDomain(id: String): Movie = Movie(
    id = id,
    title = title,
    director = director,
    year = year?.let(::toIntOrReject),
    rating = rating?.let { Rating(toIntOrReject(it)) },
    review = review,
    dateWatched = LocalDate.ofEpochDay(dateWatchedEpochDay),
    posterUrl = posterUrl
)

// Range-check the Long first: toInt() would silently truncate, e.g. 4294967303 to 7.
private fun toIntOrReject(stored: Long): Int {
    require(stored in Int.MIN_VALUE..Int.MAX_VALUE) { "Stored value $stored is out of range" }
    return stored.toInt()
}

/**
 * The exact field set the rules accept. [updatedAt] must be the server
 * timestamp marker; it is a parameter so this mapper stays JVM-pure. An unset
 * `year` or `rating` has no key at all (the rules reject null), so the
 * full-document write removes a cleared value.
 */
fun MovieDto.toFields(updatedAt: Any): Map<String, Any?> = buildMap {
    put(MovieField.TITLE, title)
    put(MovieField.DIRECTOR, director)
    year?.let { put(MovieField.YEAR, it) }
    rating?.let { put(MovieField.RATING, it) }
    put(MovieField.REVIEW, review)
    put(MovieField.DATE_WATCHED, dateWatchedEpochDay)
    posterUrl?.let { put(MovieField.POSTER_URL, it) }
    put(MovieField.UPDATED_AT, updatedAt)
}

/**
 * Reads a stored movie. Unknown fields (and `updatedAt`) are ignored; a
 * missing required field or a wrongly typed one yields `null`, so one
 * malformed document never breaks the listener. An absent or null `year` or
 * `rating` means unset; a non-integer one skips the document. A stored
 * `posterUrl` that is not a valid poster URL (see [isValidPosterUrl]) reads as
 * unset and the movie still loads.
 */
fun Map<String, Any?>.toMovieDto(): MovieDto? = MovieDto(
    title = this[MovieField.TITLE] as? String ?: return null,
    director = this[MovieField.DIRECTOR] as? String ?: return null,
    year = optionalInteger(this[MovieField.YEAR]).getOrElse { return null },
    rating = optionalInteger(this[MovieField.RATING]).getOrElse { return null },
    review = this[MovieField.REVIEW] as? String ?: return null,
    dateWatchedEpochDay = (this[MovieField.DATE_WATCHED] as? Number)?.toLong() ?: return null,
    posterUrl = (this[MovieField.POSTER_URL] as? String)?.takeIf(::isValidPosterUrl)
)

private val POSTER_URL = Regex("^https://image\\.tmdb\\.org/t/p/[A-Za-z0-9/_.-]+$")

/** The same check as the Firestore rules (`validMovie()`): https, host image.tmdb.org, at most 300 characters. */
fun isValidPosterUrl(url: String): Boolean =
    url.length <= MovieField.POSTER_URL_MAX_LENGTH && POSTER_URL.matches(url)

/** Null or absent → success(null); Long or Int → its value; anything else → failure. */
private fun optionalInteger(stored: Any?): Result<Long?> = when (stored) {
    null -> Result.success(null)
    is Long -> Result.success(stored)
    is Int -> Result.success(stored.toLong())
    else -> Result.failure(IllegalArgumentException("Not an integer: $stored"))
}

/** The [EntryCodec] of movies (movies-section design D5, D6) over this mapper. */
object MovieCodec : EntryCodec<MovieDto> {
    override fun decode(fields: Map<String, Any?>): MovieDto? = fields.toMovieDto()

    override fun encode(dto: MovieDto, updatedAt: Any): Map<String, Any?> =
        dto.toFields(updatedAt = updatedAt)
}

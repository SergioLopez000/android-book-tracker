package com.librosleidos.data.firebase

import com.librosleidos.domain.model.EntryStatus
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

/** A wishlist movie has no review in the DTO (want-to-read design D7): its domain review is always "". */
fun Movie.toDto(): MovieDto = MovieDto(
    title = title,
    director = director,
    year = year?.toLong(),
    rating = rating?.value?.toLong(),
    review = review.takeIf { status == EntryStatus.FINISHED },
    dateWatchedEpochDay = dateWatched?.toEpochDay(),
    posterUrl = posterUrl,
    status = status,
    addedAt = addedAt
)

/**
 * Throws [IllegalArgumentException] for a stored rating outside 1..10, so the repository skips it.
 * The [Movie] invariants (want-to-read design D2) are the last guard: a violation throws too.
 */
fun MovieDto.toDomain(id: String): Movie = Movie(
    id = id,
    title = title,
    director = director,
    year = year?.let(::toIntOrReject),
    rating = rating?.let { Rating(toIntOrReject(it)) },
    review = review.orEmpty(),
    dateWatched = dateWatchedEpochDay?.let(LocalDate::ofEpochDay),
    posterUrl = posterUrl,
    status = status,
    addedAt = addedAt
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
 *
 * want-to-read design D6, D7: a finished movie is written exactly as before
 * (`validFinishedMovie()`), without `status` or `addedAt`. A wishlist movie is
 * written with `status` "wishlist" and `addedAt` (its stored value, or the same
 * [updatedAt] marker when it has none yet), its `year` and `posterUrl` when set,
 * and without `rating`, `review` or the date (`validWishlistMovie()`).
 */
fun MovieDto.toFields(updatedAt: Any): Map<String, Any?> = buildMap {
    put(MovieField.TITLE, title)
    put(MovieField.DIRECTOR, director)
    year?.let { put(MovieField.YEAR, it) }
    rating?.let { put(MovieField.RATING, it) }
    review?.let { put(MovieField.REVIEW, it) }
    dateWatchedEpochDay?.let { put(MovieField.DATE_WATCHED, it) }
    posterUrl?.let { put(MovieField.POSTER_URL, it) }
    EntryStatusField.encode(status)?.let { put(EntryStatusField.KEY, it) }
    if (status == EntryStatus.WISHLIST) {
        put(EntryAddedAtField.KEY, EntryAddedAtField.encode(addedAt, marker = updatedAt))
    }
    put(MovieField.UPDATED_AT, updatedAt)
}

/**
 * Reads a stored movie. Unknown fields (and `updatedAt`) are ignored; a
 * missing required field or a wrongly typed one yields `null`, so one
 * malformed document never breaks the listener. An absent or null `year` or
 * `rating` means unset; a non-integer one skips the document. A stored
 * `posterUrl` that is not a valid poster URL (see [isValidPosterUrl]) reads as
 * unset and the movie still loads.
 *
 * want-to-read design D8 (S11): an absent, null or "finished" `status` is a
 * finished movie, which needs its `review` and date as before; "wishlist" is a
 * wishlist movie, which must have no `rating`, `review` or date; any other
 * status skips the document. `addedAt` is read only for a wishlist movie, and
 * a missing or non-timestamp value reads as `null` (the movie is still shown).
 */
fun Map<String, Any?>.toMovieDto(): MovieDto? = EntryStatusField.decode(this[EntryStatusField.KEY])
    ?.let { status -> toMovieDtoOf(status) }
    ?.takeIf { it.hasTheFieldsOfItsStatus() }

/** The fields of the stored document as a [MovieDto] of [status], or `null` when one is wrongly typed. */
private fun Map<String, Any?>.toMovieDtoOf(status: EntryStatus): MovieDto? = MovieDto(
    title = this[MovieField.TITLE] as? String ?: return null,
    director = this[MovieField.DIRECTOR] as? String ?: return null,
    year = optionalInteger(this[MovieField.YEAR]).getOrElse { return null },
    rating = optionalInteger(this[MovieField.RATING]).getOrElse { return null },
    review = when (val stored = this[MovieField.REVIEW]) {
        null, is String -> stored
        else -> return null
    },
    dateWatchedEpochDay = when (val stored = this[MovieField.DATE_WATCHED]) {
        null -> null
        is Number -> stored.toLong()
        else -> return null
    },
    posterUrl = (this[MovieField.POSTER_URL] as? String)?.takeIf(::isValidPosterUrl),
    status = status,
    addedAt = if (status == EntryStatus.WISHLIST) {
        EntryAddedAtField.decode(this[EntryAddedAtField.KEY])
    } else {
        null
    }
)

private fun MovieDto.hasTheFieldsOfItsStatus(): Boolean = when (status) {
    EntryStatus.FINISHED -> review != null && dateWatchedEpochDay != null
    EntryStatus.WISHLIST -> rating == null && review == null && dateWatchedEpochDay == null
}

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

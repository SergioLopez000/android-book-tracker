package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.Rating
import java.time.LocalDate

/** The document field names, exactly the set the Firestore rules accept. */
private object Field {
    const val TITLE = "title"
    const val AUTHOR = "author"
    const val COVER_URL = "coverUrl"
    const val RATING = "rating"
    const val REVIEW = "review"
    const val DATE_FINISHED = "dateFinishedEpochDay"
    const val UPDATED_AT = "updatedAt"
}

fun Book.toDto(): BookDto = BookDto(
    title = title,
    author = author,
    coverUrl = coverUrl,
    rating = rating?.value?.toLong(),
    review = review,
    // want-to-read slice 2a: only finished books are encoded, exactly as before;
    // the wishlist shape (no date) is encoded in slice 4a.
    dateFinishedEpochDay = requireNotNull(dateFinished) {
        "Book $id has no date finished"
    }.toEpochDay()
)

fun BookDto.toDomain(id: String): Book = Book(
    id = id,
    title = title,
    author = author,
    coverUrl = coverUrl,
    // Range-check the Long first: toInt() would silently truncate, e.g. 4294967303 to 7.
    rating = rating?.let {
        require(it in Int.MIN_VALUE..Int.MAX_VALUE) { "Stored rating $it is out of range" }
        Rating(it.toInt())
    },
    review = review,
    dateFinished = LocalDate.ofEpochDay(dateFinishedEpochDay)
)

/**
 * The exact field set the Firestore rules accept. [updatedAt] must be the
 * server timestamp marker (`FieldValue.serverTimestamp()`): the rules require
 * `updatedAt == request.time`. It is a parameter so this mapper stays JVM-pure.
 * An unrated book has no `rating` key at all: the rules reject a null rating
 * (design D4), and the full-document write then removes a cleared rating.
 */
fun BookDto.toFields(updatedAt: Any): Map<String, Any?> = buildMap {
    put(Field.TITLE, title)
    put(Field.AUTHOR, author)
    put(Field.COVER_URL, coverUrl)
    rating?.let { put(Field.RATING, it) }
    put(Field.REVIEW, review)
    put(Field.DATE_FINISHED, dateFinishedEpochDay)
    put(Field.UPDATED_AT, updatedAt)
}

/**
 * Reads a stored document. Unknown fields (and `updatedAt`) are ignored; a
 * document missing a required field or holding a wrongly typed one yields
 * `null`, so one malformed document never breaks the whole listener. An
 * absent or null `rating` means unrated; a rating that is not an integer
 * (for example a pre-change half-star 3.5, or a string) skips the document.
 */
fun Map<String, Any?>.toBookDto(): BookDto? = BookDto(
    title = this[Field.TITLE] as? String ?: return null,
    author = this[Field.AUTHOR] as? String ?: return null,
    coverUrl = this[Field.COVER_URL] as? String,
    rating = when (val stored = this[Field.RATING]) {
        null -> null
        is Long -> stored
        is Int -> stored.toLong()
        else -> return null
    },
    review = this[Field.REVIEW] as? String ?: return null,
    dateFinishedEpochDay = (this[Field.DATE_FINISHED] as? Number)?.toLong() ?: return null
)

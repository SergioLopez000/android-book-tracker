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
    rating = rating.value.toDouble(),
    review = review,
    dateFinishedEpochDay = dateFinished.toEpochDay()
)

fun BookDto.toDomain(id: String): Book = Book(
    id = id,
    title = title,
    author = author,
    coverUrl = coverUrl,
    rating = Rating(rating.toFloat()),
    review = review,
    dateFinished = LocalDate.ofEpochDay(dateFinishedEpochDay)
)

/**
 * The exact field set the Firestore rules accept. [updatedAt] must be the
 * server timestamp marker (`FieldValue.serverTimestamp()`): the rules require
 * `updatedAt == request.time`. It is a parameter so this mapper stays JVM-pure.
 */
fun BookDto.toFields(updatedAt: Any): Map<String, Any?> = mapOf(
    Field.TITLE to title,
    Field.AUTHOR to author,
    Field.COVER_URL to coverUrl,
    Field.RATING to rating,
    Field.REVIEW to review,
    Field.DATE_FINISHED to dateFinishedEpochDay,
    Field.UPDATED_AT to updatedAt
)

/**
 * Reads a stored document. Unknown fields (and `updatedAt`) are ignored; a
 * document missing a required field or holding a wrongly typed one yields
 * `null`, so one malformed document never breaks the whole listener.
 */
fun Map<String, Any?>.toBookDto(): BookDto? = BookDto(
    title = this[Field.TITLE] as? String ?: return null,
    author = this[Field.AUTHOR] as? String ?: return null,
    coverUrl = this[Field.COVER_URL] as? String,
    rating = (this[Field.RATING] as? Number)?.toDouble() ?: return null,
    review = this[Field.REVIEW] as? String ?: return null,
    dateFinishedEpochDay = (this[Field.DATE_FINISHED] as? Number)?.toLong() ?: return null
)

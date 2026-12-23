package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.EntryStatus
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

/** A wishlist book has no review in the DTO (want-to-read design D7): its domain review is always "". */
fun Book.toDto(): BookDto = BookDto(
    title = title,
    author = author,
    coverUrl = coverUrl,
    rating = rating?.value?.toLong(),
    review = review.takeIf { status == EntryStatus.FINISHED },
    dateFinishedEpochDay = dateFinished?.toEpochDay(),
    status = status,
    addedAt = addedAt
)

/** The [Book] invariants (want-to-read design D2) are the last guard: a violation throws. */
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
    review = review.orEmpty(),
    dateFinished = dateFinishedEpochDay?.let(LocalDate::ofEpochDay),
    status = status,
    addedAt = addedAt
)

/**
 * The exact field set the Firestore rules accept. [updatedAt] must be the
 * server timestamp marker (`FieldValue.serverTimestamp()`): the rules require
 * `updatedAt == request.time`. It is a parameter so this mapper stays JVM-pure.
 * An unrated book has no `rating` key at all: the rules reject a null rating
 * (design D4), and the full-document write then removes a cleared rating.
 *
 * want-to-read design D6, D7: a finished book is written exactly as before,
 * without `status` or `addedAt`. A wishlist book is written with `status`
 * "wishlist" and `addedAt` (its stored value, or the same [updatedAt] marker
 * when it has none yet), and without `rating`, `review` or the date.
 */
fun BookDto.toFields(updatedAt: Any): Map<String, Any?> = buildMap {
    put(Field.TITLE, title)
    put(Field.AUTHOR, author)
    put(Field.COVER_URL, coverUrl)
    rating?.let { put(Field.RATING, it) }
    review?.let { put(Field.REVIEW, it) }
    dateFinishedEpochDay?.let { put(Field.DATE_FINISHED, it) }
    EntryStatusField.encode(status)?.let { put(EntryStatusField.KEY, it) }
    if (status == EntryStatus.WISHLIST) {
        put(EntryAddedAtField.KEY, EntryAddedAtField.encode(addedAt, marker = updatedAt))
    }
    put(Field.UPDATED_AT, updatedAt)
}

/**
 * Reads a stored document. Unknown fields (and `updatedAt`) are ignored; a
 * document missing a required field or holding a wrongly typed one yields
 * `null`, so one malformed document never breaks the whole listener. An
 * absent or null `rating` means unrated; a rating that is not an integer
 * (for example a pre-change half-star 3.5, or a string) skips the document.
 *
 * want-to-read design D8 (S11): an absent, null or "finished" `status` is a
 * finished book, which needs its `review` and date as before; "wishlist" is a
 * wishlist book, which must have no `rating`, `review` or date; any other
 * status skips the document. `addedAt` is read only for a wishlist book, and
 * a missing or non-timestamp value reads as `null` (the book is still shown).
 */
fun Map<String, Any?>.toBookDto(): BookDto? = EntryStatusField.decode(this[EntryStatusField.KEY])
    ?.let { status -> toBookDtoOf(status) }
    ?.takeIf { it.hasTheFieldsOfItsStatus() }

/** The fields of the stored document as a [BookDto] of [status], or `null` when one is wrongly typed. */
private fun Map<String, Any?>.toBookDtoOf(status: EntryStatus): BookDto? = BookDto(
    title = this[Field.TITLE] as? String ?: return null,
    author = this[Field.AUTHOR] as? String ?: return null,
    coverUrl = this[Field.COVER_URL] as? String,
    rating = when (val stored = this[Field.RATING]) {
        null -> null
        is Long -> stored
        is Int -> stored.toLong()
        else -> return null
    },
    review = when (val stored = this[Field.REVIEW]) {
        null, is String -> stored
        else -> return null
    },
    dateFinishedEpochDay = when (val stored = this[Field.DATE_FINISHED]) {
        null -> null
        is Number -> stored.toLong()
        else -> return null
    },
    status = status,
    addedAt = if (status == EntryStatus.WISHLIST) {
        EntryAddedAtField.decode(this[EntryAddedAtField.KEY])
    } else {
        null
    }
)

private fun BookDto.hasTheFieldsOfItsStatus(): Boolean = when (status) {
    EntryStatus.FINISHED -> review != null && dateFinishedEpochDay != null
    EntryStatus.WISHLIST -> rating == null && review == null && dateFinishedEpochDay == null
}

package com.librosleidos.data.firebase

import com.librosleidos.domain.model.EntryStatus
import java.time.Instant

/**
 * The stored shape of a book (design D1): the document fields without the id
 * (the id is the document name) and without `updatedAt`, which only the server
 * writes. `rating` is the integer 1..10, or `null` when the book is unrated
 * (design D4): an unrated book is stored without the field, never as null.
 *
 * want-to-read design D7, D8: a [EntryStatus.FINISHED] book has a [review] and
 * a [dateFinishedEpochDay] and no [addedAt]; a [EntryStatus.WISHLIST] book has
 * no rating, review or date, and its [addedAt] is `null` until the server
 * stamps it.
 */
data class BookDto(
    val title: String,
    val author: String,
    val coverUrl: String?,
    val rating: Long?,
    val review: String?,
    val dateFinishedEpochDay: Long?,
    val status: EntryStatus = EntryStatus.FINISHED,
    val addedAt: Instant? = null
)

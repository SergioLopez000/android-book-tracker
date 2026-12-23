package com.librosleidos.data.firebase

import com.librosleidos.domain.model.EntryStatus
import java.time.Instant

/**
 * The stored shape of a movie (movies-section design D6): the document fields
 * without the id (the id is the document name) and without `updatedAt`, which
 * only the server writes. [year], [rating] and [posterUrl] are `null` when unset: the
 * movie is then stored without the field, never as null.
 *
 * want-to-read design D7, D8: a [EntryStatus.FINISHED] movie has a [review] and
 * a [dateWatchedEpochDay] and no [addedAt]; a [EntryStatus.WISHLIST] movie has
 * no rating, review or date (it keeps [year] and [posterUrl]), and its
 * [addedAt] is `null` until the server stamps it.
 */
data class MovieDto(
    val title: String,
    val director: String,
    val year: Long?,
    val rating: Long?,
    val review: String?,
    val dateWatchedEpochDay: Long?,
    val posterUrl: String? = null,
    val status: EntryStatus = EntryStatus.FINISHED,
    val addedAt: Instant? = null
)

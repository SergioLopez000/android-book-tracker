package com.librosleidos.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * A persisted (or about-to-be-persisted) read book.
 *
 * `id` is a client-generated, non-empty UUID string (design D1, D2), so a
 * book has an identity before it reaches any store and offline. `rating` is
 * a validated [Rating], or `null` when the book is unrated (design D1) — an
 * instance of [Book] can never carry an invalid rating.
 *
 * As a [LoggedEntry] (movies-section design D1), [loggedOn] is
 * [dateFinished] and [searchFields] are the title and the author. Both are
 * body properties, so `equals`, `copy` and the constructor are unchanged.
 *
 * want-to-read design D2: [status] and [addedAt] come last with defaults, so
 * existing constructors still build a finished book. A finished book has a
 * [dateFinished] and no [addedAt]; a wishlist book has no date, no rating and
 * an empty review, and its [addedAt] may be `null` until the server stamps it.
 * A violation throws [IllegalArgumentException].
 */
data class Book(
    override val id: String,
    override val title: String,
    val author: String,
    val coverUrl: String?,
    override val rating: Rating?,
    val review: String,
    val dateFinished: LocalDate?,
    override val status: EntryStatus = EntryStatus.FINISHED,
    override val addedAt: Instant? = null
) : LoggedEntry {
    init {
        requireStatusInvariants(dateFinished, rating, review, status, addedAt)
    }

    override val loggedOn: LocalDate? get() = dateFinished
    override val searchFields: List<String> get() = listOf(title, author)
}

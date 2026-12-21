package com.librosleidos.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * The status of a logged entry (want-to-read design D1, S3): exactly two
 * values, shared by books and movies. [FINISHED] is a read book or a watched
 * movie; [WISHLIST] is one the user plans to read or watch (S1). An enum makes
 * an undefined status unrepresentable in the domain (S2).
 */
enum class EntryStatus { FINISHED, WISHLIST }

/**
 * The status invariants shared by [Book] and [Movie] (design D2): a
 * [EntryStatus.FINISHED] entry has a [date] and no [addedAt]; a
 * [EntryStatus.WISHLIST] entry has no date, no rating and an empty review, and
 * may lack [addedAt] until the server stamps it. Throws
 * [IllegalArgumentException] on a violation.
 */
internal fun requireStatusInvariants(
    date: LocalDate?,
    rating: Rating?,
    review: String,
    status: EntryStatus,
    addedAt: Instant?
) {
    when (status) {
        EntryStatus.FINISHED -> {
            require(date != null) { "A finished entry needs a date" }
            require(addedAt == null) { "A finished entry has no date added" }
        }

        EntryStatus.WISHLIST -> {
            require(date == null) { "A wishlist entry has no date" }
            require(rating == null) { "A wishlist entry has no rating" }
            require(review.isEmpty()) { "A wishlist entry has no review" }
        }
    }
}

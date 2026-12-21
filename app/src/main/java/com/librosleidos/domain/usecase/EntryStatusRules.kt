package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.EntryStatus
import java.time.Instant
import java.time.LocalDate

/*
 * Status rules shared by [SaveBookUseCase] and [SaveMovieUseCase] (want-to-read design D5, S4).
 */

/**
 * True when a request carries any field a wishlist entry may not have: a date, a rating or a
 * non-blank comment. A blank comment is no comment, so it is not a finished field.
 */
internal fun hasFinishedFields(date: LocalDate?, rating: Int?, review: String): Boolean =
    date != null || rating != null || review.isNotBlank()

/**
 * The comment to store: a wishlist entry always stores `""` (the request was already rejected
 * when its comment was non-blank, so only a blank one reaches here); a finished one stores it as
 * typed. This keeps a whitespace-only comment from breaking the `review.isEmpty()` invariant.
 */
internal fun normalizedReview(status: EntryStatus, review: String): String =
    if (status == EntryStatus.WISHLIST) "" else review

/**
 * The date added to store: a wishlist entry keeps the request's value (`null` until the server
 * stamps it, design D6); a finished entry never has one, whatever the request carries.
 */
internal fun normalizedAddedAt(status: EntryStatus, addedAt: Instant?): Instant? =
    if (status == EntryStatus.WISHLIST) addedAt else null

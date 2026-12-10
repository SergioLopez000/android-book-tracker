package com.librosleidos.domain.model

import java.time.LocalDate

/**
 * A persisted (or about-to-be-persisted) read book.
 *
 * `id` is a client-generated, non-empty UUID string (design D1, D2), so a
 * book has an identity before it reaches any store and offline. `rating` is
 * a validated [Rating], or `null` when the book is unrated (design D1) — an
 * instance of [Book] can never carry an invalid rating.
 */
data class Book(
    val id: String,
    val title: String,
    val author: String,
    val coverUrl: String?,
    val rating: Rating?,
    val review: String,
    val dateFinished: LocalDate
)

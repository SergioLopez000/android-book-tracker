package com.librosleidos.data.firebase

/**
 * The stored shape of a book (design D1): the document fields without the id
 * (the id is the document name) and without `updatedAt`, which only the server
 * writes. `rating` is the integer 1..10, or `null` when the book is unrated
 * (design D4): an unrated book is stored without the field, never as null.
 */
data class BookDto(
    val title: String,
    val author: String,
    val coverUrl: String?,
    val rating: Long?,
    val review: String,
    val dateFinishedEpochDay: Long
)

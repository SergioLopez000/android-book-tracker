package com.librosleidos.data.firebase

/**
 * The stored shape of a book (design D1): the document fields without the id
 * (the id is the document name) and without `updatedAt`, which only the server
 * writes. `rating` is a double because Firestore numbers read back as longs or
 * doubles.
 */
data class BookDto(
    val title: String,
    val author: String,
    val coverUrl: String?,
    val rating: Double,
    val review: String,
    val dateFinishedEpochDay: Long
)

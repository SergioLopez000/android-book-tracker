package com.librosleidos.data.firebase

/**
 * The stored shape of a movie (movies-section design D6): the document fields
 * without the id (the id is the document name) and without `updatedAt`, which
 * only the server writes. [year], [rating] and [posterUrl] are `null` when unset: the
 * movie is then stored without the field, never as null.
 */
data class MovieDto(
    val title: String,
    val director: String,
    val year: Long?,
    val rating: Long?,
    val review: String,
    val dateWatchedEpochDay: Long,
    val posterUrl: String? = null
)

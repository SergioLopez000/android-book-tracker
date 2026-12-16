package com.librosleidos.domain.model

/**
 * A candidate title/year/poster result of a movie lookup (design D13). Used to prefill, never
 * lock, the movie form. There is deliberately no director field.
 */
data class MovieMetadata(val title: String, val year: Int?, val posterUrl: String?)

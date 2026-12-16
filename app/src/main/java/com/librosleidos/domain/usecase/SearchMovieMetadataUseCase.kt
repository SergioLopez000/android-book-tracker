package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.domain.port.MovieMetadataSource

/**
 * The result of a movie lookup: [unavailable] tells "Search unavailable" (source failure) from
 * "No matches" (empty [items], not unavailable).
 */
data class MovieSearchOutcome(val items: List<MovieMetadata>, val unavailable: Boolean)

/**
 * Trims the query, skips the source for a query shorter than 2 characters and turns a source
 * failure into an empty, unavailable outcome (never blocks manual entry).
 */
class SearchMovieMetadataUseCase(private val source: MovieMetadataSource) {

    suspend operator fun invoke(query: String): MovieSearchOutcome {
        val trimmed = query.trim()
        if (trimmed.length < MIN_QUERY_LENGTH) return MovieSearchOutcome(emptyList(), false)
        val result = source.search(trimmed)
        return MovieSearchOutcome(result.getOrElse { emptyList() }, result.isFailure)
    }

    private companion object {
        const val MIN_QUERY_LENGTH = 2
    }
}

package com.librosleidos.domain.port

import com.librosleidos.domain.model.MovieMetadata

/**
 * Movie metadata lookup port (design D13). Returns [Result] so callers can tell a provider
 * failure from a genuine no-match.
 */
interface MovieMetadataSource {
    suspend fun search(query: String): Result<List<MovieMetadata>>
}

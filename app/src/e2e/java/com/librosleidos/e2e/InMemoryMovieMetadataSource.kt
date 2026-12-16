package com.librosleidos.e2e

import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.domain.port.MovieMetadataSource

/**
 * Offline [MovieMetadataSource] for e2e and smoke builds: never touches the network.
 */
class InMemoryMovieMetadataSource : MovieMetadataSource {
    override suspend fun search(query: String): Result<List<MovieMetadata>> =
        Result.success(emptyList())
}

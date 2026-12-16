package com.librosleidos.e2e

import com.librosleidos.domain.model.BookMetadata
import com.librosleidos.domain.port.BookMetadataSource

/**
 * Offline [BookMetadataSource] for e2e and smoke builds: never touches the network.
 */
class InMemoryBookMetadataSource : BookMetadataSource {
    override suspend fun search(query: String): Result<List<BookMetadata>> =
        Result.success(emptyList())
}

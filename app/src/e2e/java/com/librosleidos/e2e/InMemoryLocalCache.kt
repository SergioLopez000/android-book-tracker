package com.librosleidos.e2e

import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.port.LocalCache

/**
 * Test-only [LocalCache] over the in-memory [books] and [movies]: nothing is
 * ever pending, and clearing the cache empties both (spec e2e-testing
 * "Test-Only In-Memory Wiring"), so a sign-out in the e2e build leaves no data
 * behind for the next user.
 */
class InMemoryLocalCache(
    private val books: InMemoryBookRepository,
    private val movies: InMemoryEntryRepository<Movie> = InMemoryEntryRepository()
) : LocalCache {
    override suspend fun awaitPendingWrites() = Unit

    override suspend fun terminate() = Unit

    override suspend fun clearPersistence() {
        books.clear()
        movies.clear()
    }
}

package com.librosleidos.e2e

import com.librosleidos.domain.port.LocalCache

/**
 * Test-only [LocalCache] over [InMemoryBookRepository]: nothing is ever
 * pending, and clearing the cache empties the books, so a sign-out in the e2e
 * build leaves no data behind for the next user.
 */
class InMemoryLocalCache(private val books: InMemoryBookRepository) : LocalCache {
    override suspend fun awaitPendingWrites() = Unit

    override suspend fun terminate() = Unit

    override suspend fun clearPersistence() = books.clear()
}

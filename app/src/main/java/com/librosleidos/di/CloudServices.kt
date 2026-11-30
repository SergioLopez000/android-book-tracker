package com.librosleidos.di

import com.librosleidos.domain.port.AuthGateway
import com.librosleidos.domain.port.BookRepository
import com.librosleidos.domain.port.LocalCache

/**
 * The services that talk to (or stand in for) the cloud (design D9). The app
 * class builds them through `LibrosLeidosApp.cloudServices()`, which the `e2e`
 * build type and the Robolectric smoke app override with in-memory versions.
 *
 * [bookRepository] is `null` while books still live in the on-device Room
 * database (until the Firestore adapter lands in slice 3b): the container then
 * builds its own Room repository.
 *
 * [localCache] is what sign-out clears (design D6); it defaults to a no-op for
 * the Room-backed wiring, which has no cloud cache to clear.
 */
class CloudServices(
    val auth: AuthGateway,
    val bookRepository: BookRepository? = null,
    val localCache: LocalCache = NoLocalCache
)

private object NoLocalCache : LocalCache {
    override suspend fun awaitPendingWrites() = Unit

    override suspend fun terminate() = Unit

    override suspend fun clearPersistence() = Unit
}

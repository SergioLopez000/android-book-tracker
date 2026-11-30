package com.librosleidos.domain.port

/**
 * The on-device copy of the signed-in user's data (design D6), seen from the
 * sign-out flow. Behind a port so the use case is testable on the JVM and the
 * in-memory e2e services can stand in for the Firestore cache.
 */
interface LocalCache {
    /** Suspends until every write made so far is acknowledged by the server. */
    suspend fun awaitPendingWrites()

    /** Shuts the store down; required before [clearPersistence]. */
    suspend fun terminate()

    /** Erases the cached data, so the next user of the device cannot read it. */
    suspend fun clearPersistence()
}

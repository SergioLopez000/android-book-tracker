package com.librosleidos.data.firebase

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.librosleidos.domain.port.LocalCache
import kotlinx.coroutines.tasks.await

/**
 * The Firestore instance of the app, with the persistent cache on. A terminated
 * instance is unusable, so [reset] drops it and the next [get] asks the SDK for
 * a fresh one (after a sign-out, for the next user).
 */
class PersistentFirestore(private val create: () -> FirebaseFirestore = ::persistentFirestore) {
    private var current: FirebaseFirestore? = null

    @Synchronized
    fun get(): FirebaseFirestore = current ?: create().also { current = it }

    @Synchronized
    fun reset() {
        current = null
    }
}

/** The shared instance with the persistent local cache enabled explicitly. */
private fun persistentFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance().apply {
    firestoreSettings = FirebaseFirestoreSettings.Builder()
        .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
        .build()
}

/**
 * The real [LocalCache] (design D6): `clearPersistence()` only works on a
 * terminated instance, hence the order awaited by the sign-out use case.
 * Thin SDK glue, covered by `FirestoreEmulatorIT`.
 */
class FirestoreLocalCache(private val store: PersistentFirestore) : LocalCache {

    override suspend fun awaitPendingWrites() {
        store.get().waitForPendingWrites().await()
    }

    override suspend fun terminate() {
        store.get().terminate().await()
    }

    override suspend fun clearPersistence() {
        try {
            store.get().clearPersistence().await()
        } finally {
            store.reset()
        }
    }
}

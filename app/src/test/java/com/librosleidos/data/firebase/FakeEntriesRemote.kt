package com.librosleidos.data.firebase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [EntriesRemote] for any DTO type (movies-section task 1.3.1). Like
 * [FakeBooksRemote], a write is visible to listeners at once and its
 * acknowledgement stays pending until [failPendingWrites]. [seed] stores a
 * DTO directly, as another device or a tampered document would.
 */
class FakeEntriesRemote<D> : EntriesRemote<D> {

    private val collections = MutableStateFlow<Map<String, Map<String, D>>>(emptyMap())
    private val failureListeners = mutableListOf<(Throwable) -> Unit>()

    override fun observe(collection: String): Flow<List<RemoteEntry<D>>> = collections.map { all ->
        all[collection].orEmpty().map { (id, dto) -> RemoteEntry(id, dto) }
    }

    override fun set(collection: String, id: String, dto: D, onFailure: (Throwable) -> Unit) {
        failureListeners += onFailure
        seed(collection, id, dto)
    }

    override fun delete(collection: String, id: String, onFailure: (Throwable) -> Unit) {
        failureListeners += onFailure
        collections.value = collections.value +
            (collection to (collections.value[collection].orEmpty() - id))
    }

    fun seed(collection: String, id: String, dto: D) {
        collections.value = collections.value +
            (collection to (collections.value[collection].orEmpty() + (id to dto)))
    }

    /** The DTO stored under [collection]/[id], to assert on where a write landed. */
    fun stored(collection: String, id: String): D? = collections.value[collection]?.get(id)

    /** Rejects every pending write, as the server would after an offline period. */
    fun failPendingWrites(error: Throwable) {
        val listeners = failureListeners.toList()
        failureListeners.clear()
        listeners.forEach { it(error) }
    }
}

package com.librosleidos.data.firebase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [BooksRemote]. Like the Firestore cache, a write is visible to
 * listeners at once while its server acknowledgement stays pending until the
 * test calls [failPendingWrites]; nothing here ever acknowledges on its own.
 */
class FakeBooksRemote : BooksRemote {

    private val collections = MutableStateFlow<Map<String, Map<String, BookDto>>>(emptyMap())
    private val failureListeners = mutableListOf<(Throwable) -> Unit>()

    /** Writes whose acknowledgement has not been reported. */
    val pendingWrites: Int get() = failureListeners.size

    override fun observe(collection: String): Flow<List<RemoteBook>> = collections.map { all ->
        all[collection].orEmpty().map { (id, dto) -> RemoteBook(id, dto) }
    }

    override fun set(collection: String, id: String, dto: BookDto, onFailure: (Throwable) -> Unit) {
        failureListeners += onFailure
        update(collection) { it + (id to dto) }
    }

    override fun delete(collection: String, id: String, onFailure: (Throwable) -> Unit) {
        failureListeners += onFailure
        update(collection) { it - id }
    }

    /** The ids stored under [collection], for assertions on where a write landed. */
    fun idsIn(collection: String): List<String> =
        collections.value[collection].orEmpty().keys.toList()

    /** The field map the real remote would write for [id], to assert on the stored shape. */
    fun storedFields(collection: String, id: String): Map<String, Any?>? =
        collections.value[collection]?.get(id)?.toFields(updatedAt = "server-time")

    /** Rejects every pending write, as the server would after an offline period. */
    fun failPendingWrites(error: Throwable) {
        val listeners = failureListeners.toList()
        failureListeners.clear()
        listeners.forEach { it(error) }
    }

    private fun update(collection: String, change: (Map<String, BookDto>) -> Map<String, BookDto>) {
        collections.value =
            collections.value + (collection to change(collections.value[collection].orEmpty()))
    }
}

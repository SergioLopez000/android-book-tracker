package com.librosleidos.data.firebase

import kotlinx.coroutines.flow.Flow

/** A stored book: the document id plus its fields. */
data class RemoteBook(val id: String, val dto: BookDto)

/**
 * Thin seam over the Firestore SDK for a collection of books (design D1), so
 * [FirestoreBookRepository] stays pure-JVM testable. [collection] is the full
 * collection path, for example `users/{uid}/books`.
 */
interface BooksRemote {
    /** One listener per collection; emits the whole collection (from the cache when offline). */
    fun observe(collection: String): Flow<List<RemoteBook>>

    /**
     * Fire-and-forget (design D4): returns without waiting for the server, since
     * an offline acknowledgement never arrives. [onFailure] is called if the
     * write is later rejected.
     */
    fun set(collection: String, id: String, dto: BookDto, onFailure: (Throwable) -> Unit)

    /** Fire-and-forget, like [set]. */
    fun delete(collection: String, id: String, onFailure: (Throwable) -> Unit)
}

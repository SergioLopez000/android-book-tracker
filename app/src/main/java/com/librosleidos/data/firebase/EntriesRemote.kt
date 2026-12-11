package com.librosleidos.data.firebase

import kotlinx.coroutines.flow.Flow

/** A stored entry: the document id plus its fields as a [D] (movies-section design D5). */
data class RemoteEntry<D>(val id: String, val dto: D)

/**
 * Thin seam over the Firestore SDK for a collection of entries (design D1,
 * movies-section D5), so [FirestoreEntryRepository] stays pure-JVM testable.
 * [collection] is the full collection path, for example `users/{uid}/books`.
 */
interface EntriesRemote<D> {
    /** One listener per collection; emits the whole collection (from the cache when offline). */
    fun observe(collection: String): Flow<List<RemoteEntry<D>>>

    /**
     * Fire-and-forget (design D4): returns without waiting for the server, since
     * an offline acknowledgement never arrives. [onFailure] is called if the
     * write is later rejected.
     */
    fun set(collection: String, id: String, dto: D, onFailure: (Throwable) -> Unit)

    /** Fire-and-forget, like [set]. */
    fun delete(collection: String, id: String, onFailure: (Throwable) -> Unit)
}

/**
 * The field mapping of one entry type (movies-section design D5): [decode]
 * returns `null` for a document missing a required field, and [encode] writes
 * the DTO with [updatedAt] (the server time in production).
 */
interface EntryCodec<D> {
    fun decode(fields: Map<String, Any?>): D?
    fun encode(dto: D, updatedAt: Any): Map<String, Any?>
}

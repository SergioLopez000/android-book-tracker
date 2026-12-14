package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import kotlinx.coroutines.flow.Flow

/** A write or a server read of a list needed a connection and there is none (spec "Offline Behavior of Lists"). */
class NeedsConnectionException : Exception("This needs a connection")

/**
 * Thin seam over the Firestore SDK for shared lists (design D1, D7, D8), so [FirestoreSharedListRepository]
 * and [ListCascade] stay pure-JVM testable. Document paths are full paths such as `lists/{id}/books/{bookId}`.
 */
interface ListsRemote {
    /** Throws [NeedsConnectionException] unless the server is reachable. Batches never complete offline. */
    suspend fun requireOnline(listId: String)

    /** The ids of the lists holding a member entry of [uid], through the collection-group query (D7). */
    fun observeMembershipListIds(uid: String): Flow<List<String>>

    /** The list document, `null` once it no longer exists. */
    fun observeList(listId: String): Flow<SharedList?>

    /** Writes the list and the creator's member entry in one batch. */
    suspend fun createList(list: SharedList, creator: Member)

    suspend fun members(listId: String): List<Member>

    /** The ids of the documents in `lists/{listId}/{collection}`, `books` or `movies`. */
    suspend fun entryIds(listId: String, collection: String): List<String>

    /** The codes of the invites whose `listId` is [listId]. */
    suspend fun inviteCodes(listId: String): List<String>

    /** Deletes the documents in one atomic batch of at most [ListCascade.MAX_BATCH] paths. */
    suspend fun deleteDocuments(paths: List<String>)
}

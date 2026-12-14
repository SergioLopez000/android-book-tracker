package com.librosleidos.data.firebase

/**
 * The list cascade (design D8; movies-section design D10): list books, list movies, invites, other
 * members, the list document, then the caller's own member entry, so `isMember` holds for every step. Each step is committed in batches of at most
 * [MAX_BATCH] deletes. It needs a connection, and it is idempotent: every run lists what is left, so
 * running it again after a failure resumes where it stopped.
 */
class ListCascade(private val remote: ListsRemote) {

    suspend fun run(listId: String, ownUid: String) {
        remote.requireOnline(listId)
        // Both subcollections always, whatever the kind: an empty one costs one read.
        ENTRY_COLLECTIONS.forEach { collection ->
            deleteAll(remote.entryIds(listId, collection).map { "lists/$listId/$collection/$it" })
        }
        deleteAll(remote.inviteCodes(listId).map { "invites/$it" })
        deleteAll(
            remote.members(listId).filter {
                it.uid != ownUid
            }.map { "lists/$listId/members/${it.uid}" }
        )
        deleteAll(listOf("lists/$listId"))
        deleteAll(listOf("lists/$listId/members/$ownUid"))
    }

    private suspend fun deleteAll(paths: List<String>) {
        paths.chunked(MAX_BATCH).forEach { remote.deleteDocuments(it) }
    }

    companion object {
        const val MAX_BATCH = 500

        /** The copy subcollections of a list, emptied in this order. */
        val ENTRY_COLLECTIONS = listOf("books", "movies")
    }
}

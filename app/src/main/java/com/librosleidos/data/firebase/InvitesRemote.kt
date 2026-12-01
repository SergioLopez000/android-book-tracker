package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member

/** The server denied or aborted a join transaction (a rules denial or a lost last-use race, design D13). */
class InviteRejectedException : Exception("The invite is no longer valid")

/** The reads and writes of one join transaction (design D13). */
interface InviteTransaction {
    fun invite(code: String): Invite?

    /** Raises the invite's `uses` by one and creates the member entry carrying the code. */
    fun join(invite: Invite, member: Member)
}

/**
 * Thin seam over the Firestore SDK for invite codes (design D13, D14), so [FirestoreInvites] stays pure-JVM
 * testable. Throws [NeedsConnectionException] when offline and [InviteRejectedException] on a denied join.
 */
interface InvitesRemote {
    suspend fun requireOnline()

    suspend fun invite(code: String): Invite?

    /** Whether [uid] holds a member entry of [listId], read from the server. */
    suspend fun isMember(listId: String, uid: String): Boolean

    /** Writes `invites/{code}` and `users/{uid}/invites/{code}` `{listId}` in one batch (design D14). */
    suspend fun createInvite(invite: Invite, uid: String)

    suspend fun <T> transaction(block: (InviteTransaction) -> T): T
}

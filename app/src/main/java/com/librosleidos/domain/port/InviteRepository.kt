package com.librosleidos.domain.port

import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member
import java.time.Instant

/** How a join attempt ended (spec shared-book-lists "Invite Codes"; design D13). */
sealed interface JoinResult {
    data class Joined(val listId: String) : JoinResult

    /** The caller is already a member: nothing was written and no use was consumed. */
    data class AlreadyMember(val listId: String) : JoinResult
    data object MalformedCode : JoinResult
    data object UnknownCode : JoinResult
    data object Expired : JoinResult
    data object Exhausted : JoinResult

    /** The server refused the join: the invite lost a last-use race or changed under the caller. */
    data object NoLongerValid : JoinResult
    data object NeedsConnection : JoinResult
}

/** Persistence port for invite codes (design D13, D14). Implemented against Firestore by `FirestoreInvites`. */
interface InviteRepository {
    suspend fun codeExists(code: String): Boolean

    /** Writes the invite and the creator's private `{listId}` record atomically. Needs a connection. */
    suspend fun create(invite: Invite)

    /** Joins the list of [code] in one transaction. Never throws for an expected failure: see [JoinResult]. */
    suspend fun join(code: String, member: Member, now: Instant): JoinResult
}

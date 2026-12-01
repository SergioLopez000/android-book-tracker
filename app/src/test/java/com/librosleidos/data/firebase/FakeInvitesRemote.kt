package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member

/**
 * In-memory [InvitesRemote]. [online] simulates the connection; [rejectNextTransaction] simulates the
 * server denying or aborting the join, as it does for the loser of a last-use race.
 */
class FakeInvitesRemote : InvitesRemote {
    var online = true
    var rejectNextTransaction = false

    val invites = mutableMapOf<String, Invite>()

    /** `listId` to the uids that are members. */
    val members = mutableMapOf<String, MutableSet<String>>()

    /** Every private `users/{uid}/invites/{code}` document: `(uid, code)` to its `listId`. */
    val privateInvites = mutableMapOf<Pair<String, String>, String>()

    /** Every member entry written by a join: `(listId, member, inviteCode)`. */
    val joined = mutableListOf<Triple<String, Member, String>>()

    override suspend fun requireOnline() {
        if (!online) throw NeedsConnectionException()
    }

    override suspend fun invite(code: String): Invite? = invites[code]

    override suspend fun isMember(listId: String, uid: String): Boolean =
        uid in members[listId].orEmpty()

    override suspend fun createInvite(invite: Invite, uid: String) {
        invites[invite.code] = invite
        privateInvites[uid to invite.code] = invite.listId
    }

    override suspend fun <T> transaction(block: (InviteTransaction) -> T): T {
        if (rejectNextTransaction) {
            rejectNextTransaction = false
            throw InviteRejectedException()
        }
        return block(
            object : InviteTransaction {
                override fun invite(code: String): Invite? = invites[code]

                override fun join(invite: Invite, member: Member) {
                    invites[invite.code] = invite.copy(uses = invite.uses + 1)
                    members.getOrPut(invite.listId) { mutableSetOf() } += member.uid
                    joined += Triple(invite.listId, member, invite.code)
                }
            }
        )
    }
}

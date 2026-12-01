package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.InviteRepository
import com.librosleidos.domain.port.JoinResult
import java.time.Instant

/**
 * [InviteRepository] for the signed-in [uid] over [InvitesRemote] (design D13, D14). Joining and creating
 * need a connection. A member already in the list is idempotent and consumes no use; the check runs
 * before the transaction because a non-member cannot read member entries inside it.
 */
class FirestoreInvites(private val remote: InvitesRemote, private val uid: String) :
    InviteRepository {

    override suspend fun codeExists(code: String): Boolean {
        remote.requireOnline()
        return remote.invite(code) != null
    }

    override suspend fun create(invite: Invite) {
        remote.requireOnline()
        remote.createInvite(invite, uid)
    }

    override suspend fun join(code: String, member: Member, now: Instant): JoinResult = try {
        remote.requireOnline()
        val invite = remote.invite(code)
        when {
            invite == null -> JoinResult.UnknownCode
            remote.isMember(invite.listId, uid) -> JoinResult.AlreadyMember(invite.listId)
            else -> remote.transaction { tx -> consume(tx, code, member, now) }
        }
    } catch (ignored: NeedsConnectionException) {
        JoinResult.NeedsConnection
    } catch (ignored: InviteRejectedException) {
        JoinResult.NoLongerValid
    }

    private fun consume(
        tx: InviteTransaction,
        code: String,
        member: Member,
        now: Instant
    ): JoinResult {
        val invite = tx.invite(code) ?: return JoinResult.UnknownCode
        return when {
            !invite.expiresAt.isAfter(now) -> JoinResult.Expired

            invite.uses >= invite.maxUses -> JoinResult.Exhausted

            else -> {
                tx.join(invite, member)
                JoinResult.Joined(invite.listId)
            }
        }
    }
}

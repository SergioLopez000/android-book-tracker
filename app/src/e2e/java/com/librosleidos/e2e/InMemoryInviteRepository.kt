package com.librosleidos.e2e

import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.InviteRepository
import com.librosleidos.domain.port.JoinResult
import java.time.Instant

/**
 * Test-only [InviteRepository] kept in memory (spec e2e-testing: Test-Only In-Memory Wiring). Joining adds the
 * member to [lists]; always online.
 */
class InMemoryInviteRepository(private val lists: InMemorySharedListRepository) : InviteRepository {

    private val invites = mutableMapOf<String, Invite>()

    override suspend fun codeExists(code: String): Boolean = code in invites

    override suspend fun create(invite: Invite) {
        invites[invite.code] = invite
    }

    override suspend fun join(code: String, member: Member, now: Instant): JoinResult {
        val invite = invites[code] ?: return JoinResult.UnknownCode
        return when {
            lists.members(invite.listId).any { it.uid == member.uid } ->
                JoinResult.AlreadyMember(invite.listId)

            !invite.expiresAt.isAfter(now) -> JoinResult.Expired

            invite.uses >= invite.maxUses -> JoinResult.Exhausted

            else -> {
                invites[code] = invite.copy(uses = invite.uses + 1)
                lists.addMember(invite.listId, member)
                JoinResult.Joined(invite.listId)
            }
        }
    }
}

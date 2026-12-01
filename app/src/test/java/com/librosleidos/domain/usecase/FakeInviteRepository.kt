package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.InviteRepository
import com.librosleidos.domain.port.JoinResult
import java.time.Instant

class FakeInviteRepository : InviteRepository {
    val taken = mutableSetOf<String>()
    val created = mutableListOf<Invite>()
    val joins = mutableListOf<Triple<String, Member, Instant>>()
    var joinResult: JoinResult = JoinResult.Joined("l1")

    override suspend fun codeExists(code: String): Boolean = code in taken

    override suspend fun create(invite: Invite) {
        created += invite
    }

    override suspend fun join(code: String, member: Member, now: Instant): JoinResult {
        joins += Triple(code, member, now)
        return joinResult
    }
}

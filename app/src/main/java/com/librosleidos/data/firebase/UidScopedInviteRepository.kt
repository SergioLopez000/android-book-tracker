package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.InviteRepository
import com.librosleidos.domain.port.JoinResult
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** [InviteRepository] that targets the user signed in right now (design D5, as [UidScopedSharedListRepository]). */
class UidScopedInviteRepository(
    private val authState: Flow<AuthState>,
    private val repositoryFor: (uid: String) -> InviteRepository
) : InviteRepository {

    override suspend fun codeExists(code: String): Boolean = signedIn().codeExists(code)

    override suspend fun create(invite: Invite) = signedIn().create(invite)

    override suspend fun join(code: String, member: Member, now: Instant): JoinResult =
        signedIn().join(code, member, now)

    private suspend fun signedIn(): InviteRepository = when (val state = authState.first()) {
        is AuthState.SignedIn -> repositoryFor(state.uid)
        AuthState.SignedOut -> error("No signed-in user for invites")
    }
}

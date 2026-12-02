package com.librosleidos.e2e

import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.port.AccountDeletion
import com.librosleidos.domain.port.ListMembership

/**
 * Test-only [AccountDeletion] kept in memory (spec e2e-testing: Test-Only In-Memory Wiring): always online
 * and recently signed in, so there is no reauthentication. Deleting the account signs the user out of [auth].
 */
class InMemoryAccountDeletion(private val auth: InMemoryAuthGateway) : AccountDeletion {
    override suspend fun requireOnline() = Unit

    override suspend fun hasRecentSignIn(): Boolean = true

    override suspend fun reauthenticate(): AuthResult = AuthResult.Success

    override suspend fun deleteOwnInvites() = Unit

    override suspend fun memberships(): List<ListMembership> = emptyList()

    override suspend fun deleteList(listId: String) = Unit

    override suspend fun leaveList(listId: String) = Unit

    override suspend fun deleteUserData() = Unit

    override suspend fun deleteAccount() = auth.signOut()
}

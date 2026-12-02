package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.port.AccountDeletion
import com.librosleidos.domain.port.ListMembership

/**
 * In-memory [AccountDeletion] that records every call in order. [failAt] makes the call with that name
 * throw once, as a dropped connection would; [memberships] shrinks as lists are left or deleted, so a
 * second run sees what the first one left.
 */
class FakeAccountDeletion(
    var recentSignIn: Boolean = true,
    var reauthResult: AuthResult = AuthResult.Success,
    memberships: List<ListMembership> = emptyList(),
    private val log: MutableList<String> = mutableListOf()
) : AccountDeletion {
    val calls get() = log
    var failAt: String? = null
    private val remaining = memberships.toMutableList()
    var invites = 1
        private set

    private fun step(name: String) {
        log += name
        if (failAt == name) {
            failAt = null
            throw java.io.IOException("connection dropped at $name")
        }
    }

    override suspend fun requireOnline() = step("requireOnline")

    override suspend fun hasRecentSignIn(): Boolean {
        step("hasRecentSignIn")
        return recentSignIn
    }

    override suspend fun reauthenticate(): AuthResult {
        step("reauthenticate")
        return reauthResult
    }

    override suspend fun deleteOwnInvites() {
        step("deleteOwnInvites")
        invites = 0
    }

    override suspend fun memberships(): List<ListMembership> = remaining.toList()

    override suspend fun deleteList(listId: String) {
        step("deleteList:$listId")
        remaining.removeAll { it.listId == listId }
    }

    override suspend fun leaveList(listId: String) {
        step("leaveList:$listId")
        remaining.removeAll { it.listId == listId }
    }

    override suspend fun deleteUserData() = step("deleteUserData")

    override suspend fun deleteAccount() = step("deleteAccount")
}

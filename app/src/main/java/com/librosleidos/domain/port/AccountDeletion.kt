package com.librosleidos.domain.port

import com.librosleidos.domain.model.AuthResult

/** Deletion needs a connection and there is none (spec account-deletion "Failure Handling"). */
class AccountDeletionOfflineException : Exception("Deleting the account needs a connection")

/** A list the signed-in user belongs to; [soleMember] means nobody else is left in it (design D8). */
data class ListMembership(val listId: String, val soleMember: Boolean)

/**
 * The steps of deleting the signed-in user's account (design D1, "Account Deletion"), each idempotent so
 * a run interrupted at any step can be repeated. [DeleteAccountUseCase][com.librosleidos.domain.usecase.DeleteAccountUseCase]
 * owns their order. Every step throws [AccountDeletionOfflineException] when it needs a connection.
 */
interface AccountDeletion {
    /** Throws [AccountDeletionOfflineException] unless the server is reachable. */
    suspend fun requireOnline()

    /** Whether the user signed in within the last five minutes (`auth_time`), so no reauthentication is needed. */
    suspend fun hasRecentSignIn(): Boolean

    suspend fun reauthenticate(): AuthResult

    /** Deletes every invite code the user created, while the user still belongs to its list. */
    suspend fun deleteOwnInvites()

    /** The lists the user still belongs to. */
    suspend fun memberships(): List<ListMembership>

    /** Runs the list cascade: the user is the last member (design D8, P3). */
    suspend fun deleteList(listId: String)

    /** Removes the user's own member entry; the list and its copies remain for the others (D12). */
    suspend fun leaveList(listId: String)

    /** Deletes everything under `users/{uid}`. */
    suspend fun deleteUserData()

    /** Deletes the authentication account. It runs last. */
    suspend fun deleteAccount()
}

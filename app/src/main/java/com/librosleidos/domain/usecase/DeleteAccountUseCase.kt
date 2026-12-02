package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.port.AccountDeletion
import com.librosleidos.domain.port.AccountDeletionOfflineException
import com.librosleidos.domain.port.LocalCache
import kotlin.coroutines.cancellation.CancellationException

/** How an account deletion request ended. */
sealed interface DeleteAccountResult {
    data object Done : DeleteAccountResult

    /** The user dismissed the reauthentication: nothing was deleted. */
    data object ReauthenticationDeclined : DeleteAccountResult

    /** Reauthentication failed: nothing was deleted. */
    data class ReauthenticationFailed(val reason: AuthFailure) : DeleteAccountResult

    data object NeedsConnection : DeleteAccountResult

    /** A step failed; earlier steps are idempotent, so running again resumes (spec "Failure Handling"). */
    data class Failed(val cause: Throwable) : DeleteAccountResult
}

/**
 * Spec account-deletion; design D1, D8, "Account Deletion". Order: reauthenticate (unless the sign-in is
 * recent), own invites while still a member, each membership (the sole member runs the cascade, otherwise
 * only the own entry goes, so copies stay for the others), `users/{uid}`, the account, then the local
 * cache. Nothing is deleted until reauthentication succeeded, and the cache is kept until the account
 * is gone, so a retry starts from a consistent state.
 */
class DeleteAccountUseCase(private val deletion: AccountDeletion, private val cache: LocalCache) {
    @Suppress("TooGenericExceptionCaught")
    suspend operator fun invoke(): DeleteAccountResult = try {
        deletion.requireOnline()
        when (val auth = reauthenticateIfNeeded()) {
            AuthResult.Success -> {
                deleteEverything()
                DeleteAccountResult.Done
            }

            AuthResult.Cancelled -> DeleteAccountResult.ReauthenticationDeclined

            is AuthResult.Failure -> DeleteAccountResult.ReauthenticationFailed(auth.reason)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (ignored: AccountDeletionOfflineException) {
        DeleteAccountResult.NeedsConnection
    } catch (failure: Exception) {
        DeleteAccountResult.Failed(failure)
    }

    private suspend fun reauthenticateIfNeeded(): AuthResult =
        if (deletion.hasRecentSignIn()) AuthResult.Success else deletion.reauthenticate()

    private suspend fun deleteEverything() {
        deletion.deleteOwnInvites()
        deletion.memberships().forEach {
            if (it.soleMember) deletion.deleteList(it.listId) else deletion.leaveList(it.listId)
        }
        deletion.deleteUserData()
        deletion.deleteAccount()
        cache.terminate()
        cache.clearPersistence()
    }
}

package com.librosleidos.domain.usecase

import com.librosleidos.domain.port.AuthGateway
import com.librosleidos.domain.port.LocalCache
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** How a sign-out request ended. */
sealed interface SignOutResult {
    data object Done : SignOutResult

    /** Writes were still unacknowledged after the wait: the user must confirm first. */
    data object PendingWritesWouldBeLost : SignOutResult

    data class Failed(val cause: Throwable) : SignOutResult
}

/**
 * Spec user-auth "Sign-Out Clears Local Cache"; design D6, P4. Waits up to
 * [pendingWritesTimeoutMillis] for pending writes, then signs out, terminates
 * the store and clears its cache, in that order. With [confirmed] the user has
 * accepted losing unsynced writes, so the wait is skipped.
 */
class SignOutUseCase(
    private val auth: AuthGateway,
    private val cache: LocalCache,
    private val pendingWritesTimeoutMillis: Long = PENDING_WRITES_TIMEOUT_MILLIS
) {
    @Suppress("TooGenericExceptionCaught")
    suspend operator fun invoke(confirmed: Boolean = false): SignOutResult = try {
        if (!confirmed && !pendingWritesResolved()) {
            SignOutResult.PendingWritesWouldBeLost
        } else {
            auth.signOut()
            cache.terminate()
            cache.clearPersistence()
            SignOutResult.Done
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        SignOutResult.Failed(failure)
    }

    private suspend fun pendingWritesResolved(): Boolean =
        withTimeoutOrNull(pendingWritesTimeoutMillis) { cache.awaitPendingWrites() } != null

    private companion object {
        const val PENDING_WRITES_TIMEOUT_MILLIS = 3_000L
    }
}

package com.librosleidos.domain.usecase

import com.librosleidos.domain.port.AuthGateway
import com.librosleidos.domain.port.LocalCache
import com.librosleidos.ui.auth.FakeAuthGateway
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec user-auth "Sign-Out Clears Local Cache"; design D6, P4: wait up to 3 s
 * for pending writes, then sign out, terminate and clear the cache, in that order.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SignOutUseCaseTest {

    private val calls = mutableListOf<String>()

    private var pendingWrites: suspend () -> Unit = {}
    private var failOn: String? = null

    private val auth: AuthGateway = object : AuthGateway by FakeAuthGateway() {
        override suspend fun signOut() = record("signOut")
    }

    private val cache = object : LocalCache {
        override suspend fun awaitPendingWrites() {
            calls += "awaitPendingWrites"
            pendingWrites()
        }

        override suspend fun terminate() = record("terminate")

        override suspend fun clearPersistence() = record("clearPersistence")
    }

    private fun record(call: String) {
        calls += call
        check(failOn != call) { "$call failed" }
    }

    private val useCase = SignOutUseCase(auth, cache)

    private val fullSequence =
        listOf("awaitPendingWrites", "signOut", "terminate", "clearPersistence")

    @Test
    fun `nothing pending signs out, terminates and clears in order`() = runTest {
        assertEquals(SignOutResult.Done, useCase())

        assertEquals(fullSequence, calls)
    }

    @Test
    fun `pending writes that resolve within three seconds do not warn`() = runTest {
        pendingWrites = { delay(2_999) }

        assertEquals(SignOutResult.Done, useCase())

        assertEquals(fullSequence, calls)
    }

    @Test
    fun `pending writes still unresolved after three seconds would be lost`() = runTest {
        pendingWrites = { CompletableDeferred<Unit>().await() }

        assertEquals(SignOutResult.PendingWritesWouldBeLost, useCase())

        assertEquals(3_000L, currentTime)
        assertEquals(
            "the session and the cache stay untouched",
            listOf("awaitPendingWrites"),
            calls
        )
    }

    @Test
    fun `confirming signs out anyway without waiting for the writes`() = runTest {
        pendingWrites = { CompletableDeferred<Unit>().await() }

        assertEquals(SignOutResult.Done, useCase(confirmed = true))

        assertEquals(listOf("signOut", "terminate", "clearPersistence"), calls)
        assertEquals(0L, currentTime)
    }

    @Test
    fun `a failure to clear the cache surfaces after the user is signed out`() = runTest {
        failOn = "clearPersistence"

        val result = useCase()

        assertTrue(result is SignOutResult.Failed)
        assertEquals("clearPersistence failed", (result as SignOutResult.Failed).cause.message)
        assertEquals(fullSequence, calls)
    }

    @Test
    fun `a failure to sign out surfaces and leaves the cache alone`() = runTest {
        failOn = "signOut"

        val result = useCase(confirmed = true)

        assertTrue(result is SignOutResult.Failed)
        assertEquals(listOf("signOut"), calls)
    }
}

package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.port.AccountDeletion
import com.librosleidos.domain.port.AccountDeletionOfflineException
import com.librosleidos.domain.port.ListMembership
import com.librosleidos.domain.port.LocalCache
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec account-deletion "Recent Authentication Before Any Deletion", "Data and Account Removed", "Shared
 * List Handling on Deletion" and "Failure Handling"; design D1, D8, D12 and the account-deletion order.
 */
class DeleteAccountUseCaseTest {

    private class RecordingCache(private val log: MutableList<String>) : LocalCache {
        override suspend fun awaitPendingWrites() = Unit

        override suspend fun terminate() {
            log += "terminate"
        }

        override suspend fun clearPersistence() {
            log += "clearPersistence"
        }
    }

    private val sole = ListMembership("solo", soleMember = true)
    private val shared = ListMembership("club", soleMember = false)
    private val other = ListMembership("friends", soleMember = false)
    private val log = mutableListOf<String>()
    private val cache = RecordingCache(log)

    private fun fake(
        vararg memberships: ListMembership,
        recent: Boolean = true,
        reauth: AuthResult = AuthResult.Success
    ) = FakeAccountDeletion(recent, reauth, memberships.toList(), log)

    private suspend fun run(deletion: AccountDeletion) = DeleteAccountUseCase(deletion, cache)()

    @Test
    fun `no memberships deletes invites, data and account, then clears the device`() = runTest {
        assertEquals(DeleteAccountResult.Done, run(fake()))
        assertEquals(
            listOf(
                "requireOnline",
                "hasRecentSignIn",
                "deleteOwnInvites",
                "deleteUserData",
                "deleteAccount",
                "terminate",
                "clearPersistence"
            ),
            log
        )
    }

    @Test
    fun `three memberships run in order and only the sole one cascades`() = runTest {
        assertEquals(DeleteAccountResult.Done, run(fake(shared, sole, other)))
        assertEquals(
            listOf(
                "deleteOwnInvites",
                "leaveList:club",
                "deleteList:solo",
                "leaveList:friends",
                "deleteUserData",
                "deleteAccount"
            ),
            log.filter { it != "requireOnline" && it != "hasRecentSignIn" }.take(6)
        )
    }

    @Test
    fun `an expired session reauthenticates before any deletion`() = runTest {
        assertEquals(DeleteAccountResult.Done, run(fake(sole, recent = false)))
        val firstDeletion = log.indexOf("deleteOwnInvites")
        assertTrue(log.indexOf("reauthenticate") in 0 until firstDeletion)
    }

    @Test
    fun `a recent sign-in skips the reauthentication`() = runTest {
        run(fake())
        assertTrue("reauthenticate" !in log)
    }

    @Test
    fun `declined reauthentication aborts and deletes nothing`() = runTest {
        val deletion = fake(sole, recent = false, reauth = AuthResult.Cancelled)
        assertEquals(DeleteAccountResult.ReauthenticationDeclined, run(deletion))
        assertEquals(listOf("requireOnline", "hasRecentSignIn", "reauthenticate"), log)
    }

    @Test
    fun `failed reauthentication aborts and reports why`() = runTest {
        val deletion = fake(
            sole,
            recent = false,
            reauth = AuthResult.Failure(AuthFailure.InvalidCredentials)
        )
        assertEquals(
            DeleteAccountResult.ReauthenticationFailed(AuthFailure.InvalidCredentials),
            run(deletion)
        )
        assertTrue(log.none { it.startsWith("delete") || it.startsWith("leave") })
    }

    @Test
    fun `offline deletes nothing and keeps the device data`() = runTest {
        val offline = object : AccountDeletion by fake(sole) {
            override suspend fun requireOnline() = throw AccountDeletionOfflineException()
        }
        assertEquals(DeleteAccountResult.NeedsConnection, run(offline))
        assertTrue(log.isEmpty())
    }

    @Test
    fun `a failure in the account deletion keeps the device data and a retry completes`() =
        runTest {
            val deletion = fake(shared, sole)
            deletion.failAt = "deleteAccount"
            val first = run(deletion)
            assertTrue(first is DeleteAccountResult.Failed)
            assertTrue("terminate" !in log)
            log.clear()
            assertEquals(DeleteAccountResult.Done, run(deletion))
            assertEquals(0, deletion.invites)
            assertTrue(deletion.memberships().isEmpty())
            assertTrue(log.none { it.startsWith("deleteList") || it.startsWith("leaveList") })
            assertEquals(listOf("terminate", "clearPersistence"), log.takeLast(2))
        }

    @Test
    fun `a failure while leaving a list stops before the personal data and resumes`() = runTest {
        val deletion = fake(shared, sole)
        deletion.failAt = "deleteList:solo"
        assertTrue(run(deletion) is DeleteAccountResult.Failed)
        assertTrue("deleteUserData" !in log)
        log.clear()
        assertEquals(DeleteAccountResult.Done, run(deletion))
        assertTrue(log.none { it == "leaveList:club" })
    }

    @Test
    fun `an offline failure midway is reported as needing a connection`() = runTest {
        val flaky = object : AccountDeletion by fake(shared) {
            override suspend fun deleteUserData() = throw AccountDeletionOfflineException()
        }
        assertEquals(DeleteAccountResult.NeedsConnection, run(flaky))
        assertTrue("terminate" !in log)
    }
}

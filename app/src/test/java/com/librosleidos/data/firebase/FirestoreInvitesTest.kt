package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.JoinResult
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Spec shared-book-lists "Invite Codes"; firestore-security-rules "Member Entry Validation"; design D13, D14. */
class FirestoreInvitesTest {
    private val now = Instant.parse("2026-03-01T10:00:00Z")
    private val bob = Member("bob", "Bob")
    private val remote = FakeInvitesRemote()
    private val invites = FirestoreInvites(remote, uid = "bob")

    private fun invite(expiresAt: Instant = now.plusSeconds(60), maxUses: Int = 10, uses: Int = 0) =
        Invite("ABCDEFGH2345", "l1", expiresAt, maxUses, uses)

    private fun seed(invite: Invite) {
        remote.invites[invite.code] = invite
    }

    @Test
    fun theDtoCarriesExactlyTheDeclaredFieldsAndStartsAtZeroUses() {
        val fields = InviteMapper.toFields(invite(uses = 4))

        assertEquals(setOf("listId", "expiresAt", "maxUses", "uses"), fields.keys)
        assertEquals(0, fields["uses"])
        assertEquals(10, fields["maxUses"])
        assertFalse("createdBy" in fields)
    }

    @Test
    fun theDtoRoundTripsAnInvite() {
        val original = invite()
        val stored = InviteMapper.toFields(original) + ("uses" to 3L)

        assertEquals(original.copy(uses = 3), InviteMapper.fromFields(original.code, stored))
        assertNull(InviteMapper.fromFields("X", mapOf("listId" to "l1")))
    }

    @Test
    fun creatingWritesTheInviteAndThePrivateDocumentTogether() = runTest {
        invites.create(invite())

        assertEquals(invite(), remote.invites["ABCDEFGH2345"])
        assertEquals(mapOf(("bob" to "ABCDEFGH2345") to "l1"), remote.privateInvites)
    }

    @Test
    fun creatingNeedsAConnection() = runTest {
        remote.online = false

        assertThrows(NeedsConnectionException::class.java) {
            kotlinx.coroutines.runBlocking { invites.create(invite()) }
        }
        assertEquals(emptyMap<String, Invite>(), remote.invites)
    }

    @Test
    fun aValidCodeJoinsInOneTransactionAndRecordsTheCodeOnTheMember() = runTest {
        seed(invite())

        assertEquals(JoinResult.Joined("l1"), invites.join("ABCDEFGH2345", bob, now))
        assertEquals(listOf(Triple("l1", bob, "ABCDEFGH2345")), remote.joined)
        assertEquals(1, remote.invites.getValue("ABCDEFGH2345").uses)
    }

    @Test
    fun anUnknownCodeFails() = runTest {
        assertEquals(JoinResult.UnknownCode, invites.join("ABCDEFGH2345", bob, now))
    }

    @Test
    fun theCodeIsExpiredFromItsExpiryInstantOn() = runTest {
        seed(invite(expiresAt = now))
        assertEquals(JoinResult.Expired, invites.join("ABCDEFGH2345", bob, now))

        seed(invite(expiresAt = now.plusSeconds(1)))
        assertEquals(JoinResult.Joined("l1"), invites.join("ABCDEFGH2345", bob, now))
    }

    @Test
    fun anInviteExpiredByOneSecondFails() = runTest {
        seed(invite(expiresAt = now.minus(Duration.ofSeconds(1))))

        assertEquals(JoinResult.Expired, invites.join("ABCDEFGH2345", bob, now))
        assertEquals(emptyList<Any>(), remote.joined)
    }

    @Test
    fun theLastUseStillJoinsAndTheNextOneIsExhausted() = runTest {
        seed(invite(maxUses = 3, uses = 2))
        assertEquals(JoinResult.Joined("l1"), invites.join("ABCDEFGH2345", bob, now))

        assertEquals(
            JoinResult.Exhausted,
            FirestoreInvites(remote, uid = "cy").join("ABCDEFGH2345", Member("cy", "Cy"), now)
        )
    }

    @Test
    fun aMemberAlreadyInTheListIsIdempotentAndConsumesNoUse() = runTest {
        seed(invite(expiresAt = now.minusSeconds(5)))
        remote.members["l1"] = mutableSetOf("bob")

        assertEquals(JoinResult.AlreadyMember("l1"), invites.join("ABCDEFGH2345", bob, now))
        assertEquals(0, remote.invites.getValue("ABCDEFGH2345").uses)
        assertEquals(emptyList<Any>(), remote.joined)
    }

    @Test
    fun theLoserOfALastUseRaceIsToldTheInviteIsNoLongerValid() = runTest {
        seed(invite(maxUses = 1))
        remote.rejectNextTransaction = true

        assertEquals(JoinResult.NoLongerValid, invites.join("ABCDEFGH2345", bob, now))
    }

    @Test
    fun joiningNeedsAConnection() = runTest {
        seed(invite())
        remote.online = false

        assertEquals(JoinResult.NeedsConnection, invites.join("ABCDEFGH2345", bob, now))
    }

    @Test
    fun codeExistsReflectsTheInvitesOnTheServer() = runTest {
        seed(invite())

        assertEquals(true, invites.codeExists("ABCDEFGH2345"))
        assertEquals(false, invites.codeExists("ZZZZZZZZZZZZ"))
    }
}

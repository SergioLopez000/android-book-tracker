package com.librosleidos.data.firebase

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Source
import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.JoinResult
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Integration test of the invite adapter against the Firebase emulators and the real
 * `firebase/firestore.rules` (specs shared-book-lists "Invite Codes"; firestore-security-rules "Invite Code
 * Enforcement"). Skipped without the emulator hosts, like [FirestoreListsEmulatorIT], so the default unit
 * run stays emulator-free. Run it with `scripts/run-firestore-adapter-it.sh`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FirestoreInvitesEmulatorIT {
    private val firestoreHost: String? = System.getenv("FIRESTORE_EMULATOR_HOST")
    private val authHost: String? = System.getenv("FIREBASE_AUTH_EMULATOR_HOST")

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    @Before
    fun connectToTheEmulators() {
        assumeTrue(
            "needs the Firestore and Auth emulators",
            firestoreHost != null && authHost != null
        )
        val context: Context = ApplicationProvider.getApplicationContext()
        val options = (FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()).options
        val app = FirebaseApp.initializeApp(context, options, UUID.randomUUID().toString())
        auth = FirebaseAuth.getInstance(app).apply {
            useEmulator(authHost!!.substringBefore(":"), authHost.substringAfter(":").toInt())
        }
        db = FirebaseFirestore.getInstance(app).apply {
            useEmulator(
                firestoreHost!!.substringBefore(":"),
                firestoreHost.substringAfter(":").toInt()
            )
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
    }

    private fun <T> await(block: suspend () -> T): T {
        val result = CoroutineScope(Dispatchers.Default).async { block() }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS)
        while (!result.isCompleted) {
            check(System.nanoTime() < deadline) { "Timed out waiting for the emulator" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(POLL_MILLIS)
        }
        shadowOf(Looper.getMainLooper()).idle()
        @Suppress("OPT_IN_USAGE")
        return result.getCompleted()
    }

    private fun signUp(): String = await {
        auth.createUserWithEmailAndPassword(
            "${UUID.randomUUID()}@example.com",
            "secret-123"
        ).await()
    }.user!!.uid

    private fun exists(path: String) = await {
        db.document(path).get(Source.SERVER).await()
    }.exists()

    private val now = Instant.now()

    /** Signs up a creator who owns a fresh list and an invite on it; returns the list id and the invite. */
    private fun creatorWithInvite(
        maxUses: Int = 10,
        expiresAt: Instant = now.plusSeconds(3600)
    ): Pair<String, Invite> {
        val uid = signUp()
        val list = SharedList(UUID.randomUUID().toString(), "Club")
        await { FirestoreListsRemote { db }.createList(list, Member(uid, "Ana")) }
        val invite =
            Invite(
                UUID.randomUUID().toString().replace("-", "").take(12),
                list.id,
                expiresAt,
                maxUses
            )
        await { FirestoreInvites(FirestoreInvitesRemote { db }, uid).create(invite) }
        return list.id to invite
    }

    private fun join(invite: Invite, name: String, at: Instant = now): Pair<String, JoinResult> {
        val uid = signUp()
        val result = await {
            FirestoreInvites(
                FirestoreInvitesRemote {
                    db
                },
                uid
            ).join(invite.code, Member(uid, name), at)
        }
        return uid to result
    }

    @Test
    fun aCreatedInviteCanBeJoinedOnceAndReplayConsumesNoUse() {
        val (listId, invite) = creatorWithInvite()
        assertTrue("the invite document", exists("invites/${invite.code}"))

        val (uid, result) = join(invite, "Bob")
        assertEquals(JoinResult.Joined(listId), result)
        assertTrue(exists("lists/$listId/members/$uid"))
        assertEquals(1, await { FirestoreInvitesRemote { db }.invite(invite.code) }!!.uses)

        val replay = await {
            FirestoreInvites(
                FirestoreInvitesRemote {
                    db
                },
                uid
            ).join(invite.code, Member(uid, "Bob"), now)
        }
        assertEquals(JoinResult.AlreadyMember(listId), replay)
        assertEquals(1, await { FirestoreInvitesRemote { db }.invite(invite.code) }!!.uses)
    }

    @Test
    fun anExpiredInviteAndAnUnknownCodeFail() {
        val (_, expired) = creatorWithInvite(expiresAt = now.minusSeconds(1))

        assertEquals(JoinResult.Expired, join(expired, "Bob").second)
        assertEquals(JoinResult.UnknownCode, join(expired.copy(code = "ZZZZZZZZZZZZ"), "Cy").second)
    }

    @Test
    fun theLastUseJoinsAndTheNextJoinerIsRefused() {
        val (_, invite) = creatorWithInvite(maxUses = 1)

        assertTrue(join(invite, "Bob").second is JoinResult.Joined)
        assertEquals(JoinResult.Exhausted, join(invite, "Cy").second)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 30L
        const val POLL_MILLIS = 10L
    }
}

package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.AccountDeletionOfflineException
import com.librosleidos.domain.port.ListMembership
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Design D1, D8, D12, D14 and "Account Deletion": the Firestore side of deleting an account. */
class FirebaseAccountDeletionTest {

    private val now = Instant.parse("2026-01-01T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val me = Member("me", "Me")
    private val bob = Member("bob", "Bob")
    private val lists = FakeListsRemote()
    private val account = FakeAccountRemote(lists)
    private var reauthenticated = 0
    private val deletion = FirebaseAccountDeletion(
        account = account,
        lists = lists,
        uid = "me",
        reauthenticator = {
            reauthenticated++
            AuthResult.Cancelled
        },
        clock = clock
    )

    private fun seedThreeLists() {
        lists.seedList(SharedList("solo", "Solo"), listOf(me), books = 2, invites = listOf("SOLO"))
        lists.seedList(
            SharedList("club", "Club"),
            listOf(me, bob),
            books = 3,
            invites = listOf("CLUB")
        )
        lists.seedList(SharedList("pals", "Pals"), listOf(bob, me), books = 1)
    }

    @Test
    fun `with no memberships and no data nothing is deleted and the account goes last`() = runTest {
        assertTrue(deletion.memberships().isEmpty())
        deletion.deleteOwnInvites()
        deletion.deleteUserData()
        assertTrue(lists.batches.isEmpty())
        deletion.deleteAccount()
        assertTrue(account.userDeleted)
    }

    @Test
    fun `a membership is sole only when nobody else is in the list`() = runTest {
        seedThreeLists()
        assertEquals(
            setOf(
                ListMembership("solo", true),
                ListMembership("club", false),
                ListMembership("pals", false)
            ),
            deletion.memberships().toSet()
        )
    }

    @Test
    fun `deleting the sole list removes it with its books, invites and member entry`() = runTest {
        seedThreeLists()
        deletion.deleteList("solo")
        assertTrue(lists.documentsUnder("lists/solo").isEmpty())
        assertFalse(lists.hasDocument("invites/SOLO"))
    }

    @Test
    fun `deleting a sole movie list removes its movie copies, invites and member`() = runTest {
        lists.seedList(
            SharedList("films", "Films", ListKind.MOVIES),
            listOf(me),
            invites = listOf("FILM"),
            movies = 3
        )
        lists.seedDocument("users/me/movies/mine")
        deletion.deleteList("films")
        assertTrue(lists.documentsUnder("lists/films").isEmpty())
        assertFalse(lists.hasDocument("invites/FILM"))
        assertTrue(lists.hasDocument("users/me/movies/mine"))
    }

    @Test
    fun `a sole list with an unknown kind is still deleted with its book and movie copies`() =
        runTest {
            lists.seedRawList("games", "Games", "games", me)
            lists.seedDocument("lists/games/books/b1")
            lists.seedDocument("lists/games/movies/m1")
            lists.seedDocument("users/me/movies/mine")

            deletion.deleteList("games")

            assertTrue(lists.documentsUnder("lists/games").isEmpty())
            assertTrue(lists.hasDocument("users/me/movies/mine"))
        }

    @Test
    fun `leaving a shared movie list keeps its movie copies for the others`() = runTest {
        lists.seedList(SharedList("films", "Films", ListKind.MOVIES), listOf(me, bob), movies = 2)
        deletion.leaveList("films")
        assertEquals(
            listOf(
                "lists/films/members/bob",
                "lists/films/movies/movie1",
                "lists/films/movies/movie2"
            ),
            lists.documentsUnder("lists/films/")
        )
    }

    @Test
    fun `leaving a shared list removes only the own entry and keeps the copies`() = runTest {
        seedThreeLists()
        deletion.leaveList("club")
        assertEquals(listOf("lists/club/members/me"), lists.batches.single())
        assertTrue(lists.hasDocument("lists/club"))
        assertTrue(lists.hasDocument("lists/club/books/book3"))
        assertTrue(lists.hasDocument("lists/club/members/bob"))
        assertTrue(lists.hasDocument("invites/CLUB"))
    }

    @Test
    fun `own invites go with their index entry in one batch, invite first`() = runTest {
        seedThreeLists()
        lists.seedDocument("users/me/invites/CLUB")
        deletion.deleteOwnInvites()
        assertEquals(listOf(listOf("invites/CLUB", "users/me/invites/CLUB")), lists.batches)
    }

    @Test
    fun `an index entry whose invite is already gone is deleted alone`() = runTest {
        lists.seedDocument("users/me/invites/GONE")
        deletion.deleteOwnInvites()
        assertEquals(listOf(listOf("users/me/invites/GONE")), lists.batches)
    }

    @Test
    fun `deleting the invites again after they are gone does nothing`() = runTest {
        lists.seedDocument("users/me/invites/GONE")
        deletion.deleteOwnInvites()
        deletion.deleteOwnInvites()
        assertEquals(1, lists.batches.size)
    }

    @Test
    fun `user data goes in batches of at most 500 and resumes after a failure`() = runTest {
        (1..1200).forEach { lists.seedDocument("users/me/books/b$it") }
        lists.seedDocument("users/bob/books/keep")
        lists.failOnBatch = 2
        assertThrows(java.io.IOException::class.java) {
            runTestBlocking { deletion.deleteUserData() }
        }
        deletion.deleteUserData()
        assertTrue(lists.documentsUnder("users/me/").isEmpty())
        assertTrue(lists.hasDocument("users/bob/books/keep"))
        assertEquals(listOf(500, 500, 200), lists.batches.map { it.size })
    }

    @Test
    fun `the user data enumerated for deletion is the books, the movies and the invites`() {
        assertEquals(listOf("books", "movies", "invites"), FirestoreAccountRemote.USER_COLLECTIONS)
    }

    @Test
    fun `user data deletion removes the own movies and keeps other users' ones`() = runTest {
        lists.seedDocument("users/me/books/b1")
        lists.seedDocument("users/me/movies/m1")
        lists.seedDocument("users/me/movies/m2")
        lists.seedDocument("users/bob/movies/keep")

        deletion.deleteUserData()

        assertTrue(lists.documentsUnder("users/me/").isEmpty())
        assertTrue(lists.hasDocument("users/bob/movies/keep"))
    }

    @Test
    fun `user data deletion touches only the own books, movies and invites`() = runTest {
        val others = listOf(
            "users/meX/movies/m1",
            "users/bob/books/b1",
            "users/bob/movies/m1",
            "lists/l/movies/m1"
        )
        listOf("users/me/books/b1", "users/me/movies/m0", "users/me/invites/CODE")
            .forEach(lists::seedDocument)
        (1..1100).forEach { lists.seedDocument("users/me/movies/m$it") }
        others.forEach(lists::seedDocument)

        deletion.deleteUserData()

        assertTrue(lists.documentsUnder("users/me/").isEmpty())
        assertEquals(others.sorted(), lists.documentsUnder(""))
    }

    @Test
    fun `a sign-in within five minutes is recent, a later one is not`() = runTest {
        account.lastSignIn = now - Duration.ofMinutes(5)
        assertTrue(deletion.hasRecentSignIn())
        account.lastSignIn = now - Duration.ofMinutes(5) - Duration.ofSeconds(1)
        assertFalse(deletion.hasRecentSignIn())
        account.lastSignIn = null
        assertFalse(deletion.hasRecentSignIn())
    }

    @Test
    fun `reauthentication is delegated and its result passed through`() = runTest {
        assertEquals(AuthResult.Cancelled, deletion.reauthenticate())
        assertEquals(1, reauthenticated)
    }

    @Test
    fun `offline surfaces as the domain exception, never a partial deletion`() = runTest {
        seedThreeLists()
        account.online = false
        assertThrows(AccountDeletionOfflineException::class.java) {
            runTestBlocking { deletion.requireOnline() }
        }
        lists.online = false
        assertThrows(AccountDeletionOfflineException::class.java) {
            runTestBlocking { deletion.deleteList("solo") }
        }
        assertTrue(lists.batches.isEmpty())
    }

    private fun runTestBlocking(block: suspend () -> Unit) = kotlinx.coroutines.runBlocking {
        block()
    }
}

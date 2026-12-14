package com.librosleidos.data.firebase

import com.librosleidos.data.firebase.FakeListsRemote.Companion.listPath
import com.librosleidos.data.firebase.FakeListsRemote.Companion.memberPath
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Specs shared-book-lists "Delete List", "Offline Behavior of Lists"; design D8. */
class ListCascadeTest {

    private val remote = FakeListsRemote()
    private val cascade = ListCascade(remote)
    private val list = SharedList("l1", "Club")
    private val me = Member("me", "Me")
    private val other = Member("other", "Other")

    @Test
    fun `deletes books, invites, other members, the list and the own member entry in that order`() =
        runTest {
            remote.seedList(list, listOf(me, other), books = 2, invites = listOf("CODE"))

            cascade.run("l1", "me")

            assertEquals(
                listOf(
                    listOf("lists/l1/books/book1", "lists/l1/books/book2"),
                    listOf("invites/CODE"),
                    listOf(memberPath("l1", "other")),
                    listOf(listPath("l1")),
                    listOf(memberPath("l1", "me"))
                ),
                remote.batches.map { it.sorted() }
            )
        }

    @Test
    fun `deletes books, then movies, then invites, other members, the list and the own entry`() =
        runTest {
            remote.seedList(
                list,
                listOf(me, other),
                books = 1,
                invites = listOf("CODE"),
                movies = 2
            )

            cascade.run("l1", "me")

            assertEquals(
                listOf(
                    listOf("lists/l1/books/book1"),
                    listOf("lists/l1/movies/movie1", "lists/l1/movies/movie2"),
                    listOf("invites/CODE"),
                    listOf(memberPath("l1", "other")),
                    listOf(listPath("l1")),
                    listOf(memberPath("l1", "me"))
                ),
                remote.batches.map { it.sorted() }
            )
        }

    @Test
    fun `a movie list cascade removes its movie copies, invites and members`() = runTest {
        remote.seedList(
            SharedList("l1", "Films", ListKind.MOVIES),
            listOf(me, other),
            invites = listOf("CODE"),
            movies = 3
        )
        remote.seedDocument("users/me/movies/mine")

        cascade.run("l1", "me")

        assertTrue(remote.documentsUnder("lists/l1").isEmpty())
        assertFalse(remote.hasDocument("invites/CODE"))
        assertTrue(remote.hasDocument("users/me/movies/mine"))
    }

    @Test
    fun `a book list cascade also removes stray movie copies`() = runTest {
        remote.seedList(list, listOf(me, other), books = 1, invites = listOf("CODE"))
        remote.seedDocument("lists/l1/movies/stray")

        cascade.run("l1", "me")

        assertTrue(remote.documentsUnder("lists/l1").isEmpty())
        assertFalse(remote.hasDocument("invites/CODE"))
    }

    @Test
    fun `the movie step is chunked at 500 operations too`() = runTest {
        remote.seedList(list, listOf(me), books = 1, movies = 1100)

        cascade.run("l1", "me")

        assertEquals(listOf(1, 500, 500, 100, 1, 1), remote.batches.map { it.size })
        assertTrue(remote.documentsUnder("lists/l1").isEmpty())
    }

    @Test
    fun `running again after a failure in the movie step finishes the job`() = runTest {
        remote.seedList(list, listOf(me), movies = 600)
        remote.failOnBatch = 2

        assertTrue(runCatching { cascade.run("l1", "me") }.exceptionOrNull() is java.io.IOException)
        cascade.run("l1", "me")

        assertTrue(remote.documentsUnder("lists/l1").isEmpty())
    }

    @Test
    fun `an empty step commits no batch`() = runTest {
        remote.seedList(list, listOf(me))

        cascade.run("l1", "me")

        assertEquals(listOf(listOf(listPath("l1")), listOf(memberPath("l1", "me"))), remote.batches)
    }

    @Test
    fun `a step is chunked at 500 operations`() = runTest {
        remote.seedList(list, listOf(me), books = 1200)

        cascade.run("l1", "me")

        assertEquals(listOf(500, 500, 200, 1, 1), remote.batches.map { it.size })
        assertFalse(remote.hasDocument(listPath("l1")))
    }

    @Test
    fun `running again after a mid-way failure finishes the job`() = runTest {
        remote.seedList(list, listOf(me, other), books = 600, invites = listOf("CODE"))
        remote.failOnBatch = 2

        assertTrue(runCatching { cascade.run("l1", "me") }.exceptionOrNull() is java.io.IOException)
        assertTrue(remote.hasDocument(memberPath("l1", "me")))

        cascade.run("l1", "me")

        assertFalse(remote.hasDocument(listPath("l1")))
        assertFalse(remote.hasDocument(memberPath("l1", "me")))
        assertFalse(remote.hasDocument("invites/CODE"))
        assertFalse(remote.hasDocument("lists/l1/books/book600"))
    }

    @Test
    fun `refuses without a connection and deletes nothing`() = runTest {
        remote.seedList(list, listOf(me), books = 3)
        remote.online = false

        val failure = runCatching { cascade.run("l1", "me") }.exceptionOrNull()

        assertTrue(failure is NeedsConnectionException)
        assertTrue(remote.batches.isEmpty())
    }
}

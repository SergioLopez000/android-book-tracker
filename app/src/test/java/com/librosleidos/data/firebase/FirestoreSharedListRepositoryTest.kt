package com.librosleidos.data.firebase

import app.cash.turbine.test
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.usecase.LeaveOrRemoveMemberUseCase
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Specs shared-book-lists "Create List", "Remove Member", "Delete List"; design D7, D8. */
class FirestoreSharedListRepositoryTest {

    private val remote = FakeListsRemote()
    private val repository = FirestoreSharedListRepository(remote, FakeBooksRemote(), "me")
    private val me = Member("me", "Me")
    private val other = Member("other", "Other")

    @Test
    fun `observes only the lists the user is a member of`() = runTest {
        remote.seedList(SharedList("l1", "Club"), listOf(me, other))
        remote.seedList(SharedList("l2", "Foreign"), listOf(other))

        repository.observeLists().test {
            assertEquals(listOf(SharedList("l1", "Club")), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a stored list without a kind is a book list and movies is a movie list`() = runTest {
        remote.seedRawList("old", "Old club", kind = null, member = me)
        remote.seedRawList("b", "Books", kind = "books", member = me)
        remote.seedRawList("m", "Films", kind = "movies", member = me)

        assertEquals(
            setOf(
                SharedList("old", "Old club", ListKind.BOOKS),
                SharedList("b", "Books", ListKind.BOOKS),
                SharedList("m", "Films", ListKind.MOVIES)
            ),
            repository.observeLists().first().toSet()
        )
    }

    @Test
    fun `a list with an unknown or wrongly typed kind is not emitted`() = runTest {
        remote.seedRawList("g", "Games", kind = "games", member = me)
        remote.seedRawList("n", "Number", kind = 1L, member = me)
        remote.seedRawList("m", "Films", kind = "movies", member = me)

        assertEquals(
            listOf(SharedList("m", "Films", ListKind.MOVIES)),
            repository.observeLists().first()
        )
    }

    @Test
    fun `create passes the movie kind to the remote`() = runTest {
        repository.createList(SharedList("l1", "Films", ListKind.MOVIES), me)

        assertEquals(listOf(SharedList("l1", "Films", ListKind.MOVIES) to me), remote.created)
        assertEquals(
            listOf(SharedList("l1", "Films", ListKind.MOVIES)),
            repository.observeLists().first()
        )
    }

    @Test
    fun `the movies of a list live under its movies collection, apart from its books`() = runTest {
        val movies = FakeEntriesRemote<MovieDto>()
        val withMovies = FirestoreSharedListRepository(remote, FakeBooksRemote(), "me", movies)
        val movie =
            Movie("m1", "Past Lives", "Celine Song", 2023, Rating(8), "", LocalDate.of(2025, 2, 22))
        val listMovies = withMovies.movieRepositoryFor("l1")

        listMovies.save(movie)

        assertEquals(movie.toDto(), movies.stored("lists/l1/movies", "m1"))
        assertEquals(
            listOf(movie),
            listMovies.observe(BookSort.DATE_FINISHED_DESC, null, null).first()
        )
        assertEquals(null, withMovies.movieRepositoryFor("l2").findById("m1"))
        assertEquals(null, withMovies.bookRepositoryFor("l1").findById("m1"))
    }

    @Test
    fun `create writes the list and the creator member together`() = runTest {
        repository.createList(SharedList("l1", "Club"), me)

        assertEquals(listOf(SharedList("l1", "Club") to me), remote.created)
    }

    @Test
    fun `create needs a connection`() = runTest {
        remote.online = false

        val failure = runCatching {
            repository.createList(SharedList("l1", "Club"), me)
        }.exceptionOrNull()

        assertTrue(failure is NeedsConnectionException)
        assertTrue(remote.created.isEmpty())
    }

    @Test
    fun `removing a member deletes only that member entry`() = runTest {
        remote.seedList(SharedList("l1", "Club"), listOf(me, other))

        repository.removeMember("l1", "other")

        assertEquals(listOf(listOf(FakeListsRemote.memberPath("l1", "other"))), remote.batches)
    }

    @Test
    fun `the last member leaving a movie list deletes its movie copies`() = runTest {
        remote.seedList(SharedList("l1", "Films", ListKind.MOVIES), listOf(me), movies = 2)

        LeaveOrRemoveMemberUseCase(repository)("l1", "me")

        assertTrue(remote.documentsUnder("lists/l1").isEmpty())
    }

    @Test
    fun `the last member leaving runs the cascade`() = runTest {
        remote.seedList(SharedList("l1", "Club"), listOf(me), books = 1)

        LeaveOrRemoveMemberUseCase(repository)("l1", "me")

        assertFalse(remote.hasDocument("lists/l1"))
        assertFalse(remote.hasDocument("lists/l1/books/book1"))
    }

    @Test
    fun `two concurrent leaves leave an orphan list that nobody can reach`() = runTest {
        // Both members read "someone else remains" before either deletes: the accepted orphan (design D8).
        remote.seedList(SharedList("l1", "Club"), listOf(me, other))
        val staleMembers = repository.members("l1")
        assertEquals(2, staleMembers.size)

        repository.removeMember("l1", "me")
        repository.removeMember("l1", "other")

        assertTrue(remote.hasDocument("lists/l1"))
        repository.observeLists().test {
            assertEquals(emptyList<SharedList>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}

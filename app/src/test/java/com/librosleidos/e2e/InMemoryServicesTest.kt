package com.librosleidos.e2e

import app.cash.turbine.test
import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The e2e in-memory wiring (spec e2e-testing: Test-Only In-Memory Wiring)
 * works with no network and no Firebase: it signs in as a synthetic user and
 * round-trips a book. The classes live in `app/src/e2e` and are compiled into
 * the unit-test source set so the standard unit-test job covers them.
 */
class InMemoryServicesTest {

    private fun book(id: String, title: String = "Dune") = Book(
        id = id,
        title = title,
        author = "Frank Herbert",
        coverUrl = null,
        rating = Rating(9),
        review = "",
        dateFinished = LocalDate.of(2026, 1, 15)
    )

    private suspend fun InMemoryBookRepository.allBooks() =
        observe(BookSort.DATE_FINISHED_DESC, null, null).first()

    @Test
    fun inMemoryAuth_startsSignedInAsTheTestUser() = runTest {
        val auth = InMemoryAuthGateway()

        assertEquals(AuthState.SignedIn(InMemoryAuthGateway.TEST_UID), auth.authState.first())
    }

    @Test
    fun inMemoryAuth_emailFlowsSignInOfflineAsAUserDerivedFromTheEmail() = runTest {
        val auth = InMemoryAuthGateway(initial = AuthState.SignedOut)

        assertEquals(AuthResult.Success, auth.signInWithEmail("ana@example.com", "pw"))
        assertEquals(AuthState.SignedIn("e2e-ana@example.com"), auth.authState.first())
        auth.signOut()
        assertEquals(AuthResult.Success, auth.register("bo@example.com", "pw"))
        assertEquals(AuthState.SignedIn("e2e-bo@example.com"), auth.authState.first())
    }

    @Test
    fun inMemoryAuth_googleSignsInAsTheTestUser_andResetKeepsTheStateUntouched() = runTest {
        val auth = InMemoryAuthGateway(initial = AuthState.SignedOut)

        assertEquals(AuthResult.Success, auth.sendPasswordReset("ana@example.com"))
        assertEquals(AuthState.SignedOut, auth.authState.first())
        assertEquals(AuthResult.Success, auth.signInWithGoogle())
        assertEquals(AuthState.SignedIn(InMemoryAuthGateway.TEST_UID), auth.authState.first())
    }

    @Test
    fun inMemoryAuth_signOutThenSignInAsSwitchesUsers() = runTest {
        val auth = InMemoryAuthGateway()

        auth.authState.test {
            assertEquals(AuthState.SignedIn(InMemoryAuthGateway.TEST_UID), awaitItem())
            auth.signOut()
            assertEquals(AuthState.SignedOut, awaitItem())
            auth.signInAs("other-user")
            assertEquals(AuthState.SignedIn("other-user"), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun inMemoryAuth_canStartSignedOut() = runTest {
        val auth = InMemoryAuthGateway(initial = AuthState.SignedOut)

        assertEquals(AuthState.SignedOut, auth.authState.first())
    }

    @Test
    fun inMemoryRepository_roundTripsABookWithoutNetwork() = runTest {
        val repository = InMemoryBookRepository()
        val saved = book(id = "11111111-aaaa-bbbb-cccc-000000000001")

        repository.save(saved)

        assertEquals(saved, repository.findById(saved.id))
        assertEquals(listOf(saved), repository.allBooks())
    }

    @Test
    fun inMemoryRepository_deleteRemovesTheBookAndUnknownIdsAreNull() = runTest {
        val repository = InMemoryBookRepository()
        repository.save(book(id = "a"))
        repository.save(book(id = "b", title = "Emma"))

        repository.delete("a")

        assertNull(repository.findById("a"))
        assertEquals(listOf("b"), repository.allBooks().map { it.id })
    }

    @Test
    fun inMemoryRepository_saveWithAnExistingIdReplacesTheBook() = runTest {
        val repository = InMemoryBookRepository()
        repository.save(book(id = "a", title = "Old"))

        repository.save(book(id = "a", title = "New"))

        assertEquals("New", repository.findById("a")?.title)
        assertEquals(1, repository.allBooks().size)
    }

    @Test
    fun inMemoryCache_signOutKeepsTheBooksUntilItIsClearedThenEmptiesThem() = runTest {
        val repository = InMemoryBookRepository()
        repository.save(book(id = "a"))
        repository.save(book(id = "b", title = "Emma"))
        val cache = InMemoryLocalCache(repository)

        cache.awaitPendingWrites()
        cache.terminate()
        assertEquals(listOf("a", "b"), repository.allBooks().map { it.id }.sorted())
        cache.clearPersistence()

        assertEquals(emptyList<Book>(), repository.allBooks())
    }

    private suspend fun InMemoryEntryRepository<Movie>.allMovies() =
        observe(BookSort.DATE_FINISHED_DESC, null, null).first()

    private fun movie(id: String) = Movie(
        id = id,
        title = "Past Lives",
        director = "Celine Song",
        year = 2023,
        rating = Rating(8),
        review = "",
        dateWatched = LocalDate.of(2025, 2, 22)
    )

    @Test
    fun inMemoryEntries_observeKeepsTheRequestedStatus_finishedByDefault() = runTest {
        val books = InMemoryBookRepository()
        val wanted = Book(
            id = "w1",
            title = "Kindred",
            author = "Octavia E. Butler",
            coverUrl = null,
            rating = null,
            review = "",
            dateFinished = null,
            status = EntryStatus.WISHLIST,
            addedAt = Instant.parse("2026-03-01T10:00:00Z")
        )
        books.save(book(id = "b1"))
        books.save(wanted)

        assertEquals(listOf("b1"), books.allBooks().map { it.id })
        assertEquals(
            listOf(wanted),
            books.observe(BookSort.DATE_FINISHED_DESC, null, null, EntryStatus.WISHLIST).first()
        )
    }

    /** A clock that moves one minute forward on every read, from [start]. */
    private class SteppingClock(private var next: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId?): Clock = this

        override fun instant(): Instant = next.also { next = next.plusSeconds(60) }
    }

    private val start = Instant.parse("2026-03-02T10:00:00Z")

    private fun wish(id: String, title: String, addedAt: Instant? = null) = Book(
        id = id,
        title = title,
        author = "Author",
        coverUrl = null,
        rating = null,
        review = "",
        dateFinished = null,
        status = EntryStatus.WISHLIST,
        addedAt = addedAt
    )

    /** want-to-read task 2b.4 (design D6): the e2e store stands in for the server marker. */
    @Test
    fun inMemoryEntries_stampAWishlistEntrySavedWithoutADateAddedWithTheCurrentInstant() = runTest {
        val books = InMemoryBookRepository(SteppingClock(start))

        books.save(wish("w1", "Kindred"))

        assertEquals(wish("w1", "Kindred", addedAt = start), books.findById("w1"))
    }

    @Test
    fun inMemoryEntries_keepAGivenDateAddedAndLeaveFinishedEntriesUnstamped() = runTest {
        val books = InMemoryBookRepository(SteppingClock(start))
        val given = Instant.parse("2025-01-01T08:30:00.123456Z")

        books.save(wish("w1", "Kindred", addedAt = given))
        books.save(book(id = "b1"))

        assertEquals(wish("w1", "Kindred", addedAt = given), books.findById("w1"))
        assertEquals(book(id = "b1"), books.findById("b1"))
    }

    @Test
    fun inMemoryEntries_stampWishlistMoviesAndOrderTheQueueByDateAdded() = runTest {
        val movies = InMemoryEntryRepository<Movie>(SteppingClock(start))
        val wanted = Movie(
            "m1",
            "Zama",
            "Lucrecia Martel",
            2017,
            null,
            "",
            null,
            "https://p/z.jpg",
            EntryStatus.WISHLIST
        )
        val later = Movie(
            "m2",
            "Aftersun",
            "Charlotte Wells",
            2022,
            null,
            "",
            null,
            status = EntryStatus.WISHLIST
        )

        movies.save(wanted)
        movies.save(later)

        assertEquals(wanted.copy(addedAt = start), movies.findById("m1"))
        assertEquals(
            listOf("m1", "m2"),
            movies.observe(BookSort.DATE_FINISHED_DESC, null, null, EntryStatus.WISHLIST)
                .first()
                .map { it.id }
        )
    }

    @Test
    fun inMemoryMovies_areStoredApartFromTheBooks() = runTest {
        val books = InMemoryBookRepository()
        val movies = InMemoryEntryRepository<Movie>()

        movies.save(movie("m1"))

        assertEquals(listOf(movie("m1")), movies.allMovies())
        assertEquals(emptyList<Book>(), books.allBooks())
    }

    @Test
    fun inMemoryCache_clearPersistenceEmptiesTheBooksAndTheMovies() = runTest {
        val books = InMemoryBookRepository()
        val movies = InMemoryEntryRepository<Movie>()
        books.save(book(id = "b1"))
        movies.save(movie("m1"))
        val cache = InMemoryLocalCache(books, movies)

        cache.terminate()
        assertEquals("m1", movies.findById("m1")?.id)
        cache.clearPersistence()

        assertEquals(emptyList<Book>(), books.allBooks())
        assertEquals(emptyList<Movie>(), movies.allMovies())
    }

    @Test
    fun inMemorySharedLists_createRemoveAndDeleteWithoutNetwork() = runTest {
        val lists = InMemorySharedListRepository()
        val me = com.librosleidos.domain.model.Member("u1", "Me")
        val friend = com.librosleidos.domain.model.Member("u2", "Friend")
        val club = com.librosleidos.domain.model.SharedList("l1", "Club")

        lists.createList(club, me)
        lists.addMember("l1", friend)
        lists.booksOf("l1").save(book("b1"))
        assertEquals(listOf(club), lists.observeLists().first())
        assertEquals(listOf(me, friend), lists.members("l1"))

        lists.removeMember("l1", "u2")
        assertEquals(listOf(me), lists.members("l1"))
        assertEquals("b1", lists.booksOf("l1").allBooks().single().id)

        lists.deleteList("l1")
        assertEquals(
            emptyList<com.librosleidos.domain.model.SharedList>(),
            lists.observeLists().first()
        )
        assertEquals(emptyList<Book>(), lists.booksOf("l1").allBooks())
    }

    @Test
    fun inMemorySharedLists_keepTheKindAndAMovieStoreApartFromTheBooks() = runTest {
        val lists = InMemorySharedListRepository()
        val me = com.librosleidos.domain.model.Member("u1", "Me")
        val films = com.librosleidos.domain.model.SharedList(
            "l1",
            "Films",
            com.librosleidos.domain.model.ListKind.MOVIES
        )
        lists.createList(films, me)

        lists.moviesOf("l1").save(movie("m1"))
        lists.booksOf("l1").save(book("b1"))

        assertEquals(listOf(films), lists.observeLists().first())
        assertEquals(listOf(movie("m1")), lists.moviesOf("l1").allMovies())
        assertEquals(listOf("b1"), lists.booksOf("l1").allBooks().map { it.id })
        assertEquals(emptyList<Movie>(), lists.moviesOf("l2").allMovies())
    }

    @Test
    fun inMemorySharedLists_deleteListDropsTheBooksAndTheMovies() = runTest {
        val lists = InMemorySharedListRepository()
        lists.createList(
            com.librosleidos.domain.model.SharedList("l1", "Films"),
            com.librosleidos.domain.model.Member("u1", "Me")
        )
        lists.moviesOf("l1").save(movie("m1"))
        lists.booksOf("l1").save(book("b1"))

        lists.deleteList("l1")

        assertEquals(emptyList<Movie>(), lists.moviesOf("l1").allMovies())
        assertEquals(emptyList<Book>(), lists.booksOf("l1").allBooks())
    }
}

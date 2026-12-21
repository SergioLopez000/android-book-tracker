package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * want-to-read slice 3 regression cases from the independent verify (design D5; spec book-entry
 * "Book Status", movie-entry "Movie Status", shared-book-lists "Only Finished Entries in
 * Lists"). The clock is fixed at 2026-06-15.
 */
class SaveEntryStatusRulesTest {

    private val today = LocalDate.of(2026, 6, 15)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val added = Instant.parse("2026-03-01T10:00:00.123456Z")
    private val poster = "https://image.tmdb.org/t/p/w185/a.jpg"

    private val dune = Book(
        id = "b1",
        title = "Dune",
        author = "Frank Herbert",
        coverUrl = null,
        rating = Rating(9),
        review = "Great.",
        dateFinished = LocalDate.of(2026, 1, 15)
    )

    private val books = FakeBookRepository()
    private val movies = FakeMovieRepository()
    private var counter = 0
    private val newId = { "generated-${++counter}" }

    private fun bookUseCase(repository: FakeBookRepository = books, allowWishlist: Boolean = true) =
        SaveBookUseCase(repository, newId = newId, clock = clock, allowWishlist = allowWishlist)

    private fun movieUseCase(allowWishlist: Boolean = true) =
        SaveMovieUseCase(movies, newId = newId, clock = clock, allowWishlist = allowWishlist)

    private fun bookRequest(
        id: String? = null,
        rating: Int? = null,
        review: String = "",
        dateFinished: LocalDate? = null,
        status: EntryStatus = EntryStatus.WISHLIST,
        addedAt: Instant? = null
    ) = SaveBookRequest(
        id = id,
        title = "Dune",
        author = "Frank Herbert",
        rating = rating,
        review = review,
        dateFinished = dateFinished,
        status = status,
        addedAt = addedAt
    )

    private fun movieRequest(
        year: Int? = 2023,
        rating: Int? = null,
        review: String = "",
        dateWatched: LocalDate? = null,
        status: EntryStatus = EntryStatus.WISHLIST,
        addedAt: Instant? = null
    ) = SaveMovieRequest(
        title = "Past Lives",
        director = "Celine Song",
        year = year,
        rating = rating,
        review = review,
        dateWatched = dateWatched,
        posterUrl = poster,
        status = status,
        addedAt = addedAt
    )

    private fun rejected(reason: SaveBookRejection) = SaveBookOutcome.Rejected(reason)

    private fun rejected(reason: SaveMovieRejection) = SaveMovieOutcome.Rejected(reason)

    private suspend fun FakeBookRepository.all(): List<Book> = EntryStatus.entries.flatMap {
        observe(BookSort.DATE_FINISHED_DESC, null, null, it).first()
    }

    @Test
    fun `wishlist finished fields win over an invalid rating and a future date`() = runTest {
        val hasFields = rejected(SaveBookRejection.WISHLIST_HAS_FINISHED_FIELDS)
        val useCase = bookUseCase()

        assertEquals(hasFields, useCase(bookRequest(rating = 11)))
        assertEquals(hasFields, useCase(bookRequest(rating = 0)))
        assertEquals(hasFields, useCase(bookRequest(dateFinished = today.plusDays(1))))
        assertEquals(hasFields, useCase(bookRequest(review = "\nx\n")))
        assertEquals(0, books.saveCount)
        assertEquals(emptyList<Book>(), books.all())
    }

    @Test
    fun `on a list the wishlist is not allowed even with finished fields`() = runTest {
        val book = bookUseCase(allowWishlist = false)(
            bookRequest(rating = 7, review = "Great", dateFinished = today)
        )
        val movie = movieUseCase(allowWishlist = false)(
            movieRequest(rating = 6, review = "Loved it", dateWatched = today)
        )

        assertEquals(rejected(SaveBookRejection.WISHLIST_NOT_ALLOWED), book)
        assertEquals(rejected(SaveMovieRejection.WISHLIST_NOT_ALLOWED), movie)
        assertEquals(0, books.saveCount)
        assertEquals(0, movies.saveCount)
        assertEquals(emptyList<Movie>(), movies.stored)
    }

    @Test
    fun `finished checks reject the rating before a future date, and a missing date`() = runTest {
        val useCase = bookUseCase()
        val finished = bookRequest(status = EntryStatus.FINISHED)

        assertEquals(
            rejected(SaveBookRejection.INVALID_RATING),
            useCase(finished.copy(rating = 11, dateFinished = today.plusDays(1)))
        )
        assertEquals(
            rejected(SaveBookRejection.FUTURE_DATE_FINISHED),
            useCase(finished.copy(dateFinished = today.plusDays(1)))
        )
        assertEquals(rejected(SaveBookRejection.MISSING_DATE_FINISHED), useCase(finished))
        assertEquals(0, books.saveCount)

        val saved = useCase(finished.copy(rating = 9, dateFinished = today))

        assertEquals(SaveBookOutcome.Saved("generated-1"), saved)
        assertEquals(Rating(9), books.findById("generated-1")?.rating)
    }

    @Test
    fun `a rejected wishlist edit leaves the stored finished book unchanged`() = runTest {
        val personal = FakeBookRepository(seed = listOf(dune))
        val list = FakeBookRepository(seed = listOf(dune))

        assertEquals(
            rejected(SaveBookRejection.WISHLIST_HAS_FINISHED_FIELDS),
            bookUseCase(personal)(bookRequest(id = "b1", rating = 9, review = "Great."))
        )
        assertEquals(
            rejected(SaveBookRejection.WISHLIST_NOT_ALLOWED),
            bookUseCase(list, allowWishlist = false)(bookRequest(id = "b1"))
        )
        for (repository in listOf(personal, list)) {
            assertEquals(0, repository.saveCount)
            assertEquals(listOf(dune), repository.all())
        }
    }

    @Test
    fun `a finished book moved back to the wishlist loses its finished fields`() = runTest {
        val personal = FakeBookRepository(seed = listOf(dune))

        val outcome = bookUseCase(personal)(bookRequest(id = "b1", addedAt = added))

        assertEquals(SaveBookOutcome.Saved("b1"), outcome)
        val expected = Book(
            id = "b1",
            title = "Dune",
            author = "Frank Herbert",
            coverUrl = null,
            rating = null,
            review = "",
            dateFinished = null,
            status = EntryStatus.WISHLIST,
            addedAt = added
        )
        assertEquals(listOf(expected), personal.all())
    }

    @Test
    fun `a finished book keeps a whitespace-only review as typed`() = runTest {
        val request =
            bookRequest(review = "  ", dateFinished = today, status = EntryStatus.FINISHED)

        assertEquals(SaveBookOutcome.Saved("generated-1"), bookUseCase()(request))
        assertEquals("  ", books.findById("generated-1")?.review)
    }

    @Test
    fun `movie status rules come after the year and a valid wishlist movie keeps its metadata`() =
        runTest {
            val useCase = movieUseCase()
            val watched = movieRequest(status = EntryStatus.FINISHED)

            assertEquals(
                rejected(SaveMovieRejection.INVALID_YEAR),
                useCase(movieRequest(year = 2027, rating = 6))
            )
            assertEquals(
                rejected(SaveMovieRejection.WISHLIST_HAS_FINISHED_FIELDS),
                useCase(movieRequest(rating = 6))
            )
            assertEquals(rejected(SaveMovieRejection.MISSING_DATE_WATCHED), useCase(watched))
            assertEquals(
                rejected(SaveMovieRejection.FUTURE_DATE_WATCHED),
                useCase(watched.copy(dateWatched = today.plusDays(1)))
            )
            assertEquals(0, movies.saveCount)
            assertEquals(emptyList<Movie>(), movies.stored)

            val saved = useCase(movieRequest(review = " \t", addedAt = added))

            assertEquals(SaveMovieOutcome.Saved("generated-1"), saved)
            val expected = Movie(
                id = "generated-1",
                title = "Past Lives",
                director = "Celine Song",
                year = 2023,
                rating = null,
                review = "",
                dateWatched = null,
                posterUrl = poster,
                status = EntryStatus.WISHLIST,
                addedAt = added
            )
            assertEquals(listOf(expected), movies.stored)
        }
}

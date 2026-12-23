package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.YearCount
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * reading-stats task 1.2.1. Spec: library-statistics "Statistics Count All
 * Entries of the Section" and "Separate Book and Movie Statistics" (S1, S2).
 */
class GetEntryStatsUseCaseTest {

    private fun book(id: String, date: String) =
        Book(id, "t$id", "a", null, null, "", LocalDate.parse(date))

    private fun movie(id: String, date: String) =
        Movie(id, "t$id", "d", null, null, "", LocalDate.parse(date))

    @Test
    fun `emits the counts per year of all the entries`() = runTest {
        val repository = FakeBookRepository(
            listOf(book("1", "2024-01-05"), book("2", "2024-12-31"), book("3", "2023-06-01"))
        )

        assertEquals(
            listOf(YearCount(2024, 2), YearCount(2023, 1)),
            GetEntryStatsUseCase(repository)().first()
        )
    }

    /** want-to-read task 2b.3 (design D14, S8): wishlist entries are not counted. */
    @Test
    fun `counts finished entries only`() = runTest {
        val books = FakeBookRepository(
            listOf(
                book("1", "2024-01-05"),
                Book("w", "Kindred", "a", null, null, "", null, EntryStatus.WISHLIST)
            )
        )
        val movies = FakeMovieRepository(
            listOf(
                movie("1", "2023-01-05"),
                Movie("w", "Tár", "d", null, null, "", null, status = EntryStatus.WISHLIST)
            )
        )

        assertEquals(listOf(YearCount(2024, 1)), GetEntryStatsUseCase(books)().first())
        assertEquals(EntryStatus.FINISHED, books.lastRequestedStatus)
        assertEquals(listOf(YearCount(2023, 1)), GetEntryStatsUseCase(movies)().first())
    }

    @Test
    fun `only wishlist entries give no rows`() = runTest {
        val books = FakeBookRepository(
            listOf(Book("w", "Kindred", "a", null, null, "", null, EntryStatus.WISHLIST))
        )

        assertEquals(emptyList<YearCount>(), GetEntryStatsUseCase(books)().first())
    }

    @Test
    fun `adding an entry re-emits`() = runTest {
        val repository = FakeBookRepository(listOf(book("1", "2024-01-05")))
        val stats = GetEntryStatsUseCase(repository)
        assertEquals(listOf(YearCount(2024, 1)), stats().first())

        repository.save(book("2", "2024-02-02"))

        assertEquals(listOf(YearCount(2024, 2)), stats().first())
    }

    @Test
    fun `requests every entry without filters`() = runTest {
        val repository = FakeBookRepository()

        GetEntryStatsUseCase(repository)().first()

        assertEquals(BookSort.DATE_FINISHED_DESC, repository.lastRequestedSort)
        assertNull(repository.lastRequestedMinRating)
        assertNull(repository.lastRequestedFromEpochDay)
    }

    @Test
    fun `books and movies are counted separately through the same use case`() = runTest {
        val books = FakeBookRepository(listOf(book("1", "2024-01-05")))
        val movies = FakeMovieRepository(listOf(movie("1", "2024-01-05"), movie("2", "2022-01-05")))

        assertEquals(listOf(YearCount(2024, 1)), GetEntryStatsUseCase(books)().first())
        assertEquals(
            listOf(YearCount(2024, 1), YearCount(2022, 1)),
            GetEntryStatsUseCase(movies)().first()
        )
    }
}

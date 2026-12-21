package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Rating
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Task 2.5 (design: GetBooksUseCase delegates sort/minRating to the
 * repository). Spec: "List Read Books", "Sort Book List", "Filter by
 * Minimum Rating".
 *
 * Task 4.1 (design D8): [DateRangeFilter] resolves to a nullable
 * epoch-day lower bound via an injected [Clock], deterministically
 * testable with [Clock.fixed]. Spec: "Filter by Date Range".
 */
class GetBooksUseCaseTest {

    private val repository = FakeBookRepository()
    private val useCase = GetBooksUseCase(repository)

    @Test
    fun `delegates sort and the minimum of the rating filter to the repository`() = runTest {
        useCase(BookSort.RATING_DESC, minRating = MinRatingFilter.FIVE_PLUS).first()

        assertEquals(BookSort.RATING_DESC, repository.lastRequestedSort)
        assertEquals(5, repository.lastRequestedMinRating)
    }

    @Test
    fun `ALL requests no minimum rating`() = runTest {
        useCase(BookSort.DATE_FINISHED_DESC, minRating = MinRatingFilter.EIGHT_PLUS).first()
        useCase(BookSort.DATE_FINISHED_DESC, minRating = MinRatingFilter.ALL).first()

        assertNull(repository.lastRequestedMinRating)
    }

    @Test
    fun `EIGHT_PLUS requests a minimum of 8`() = runTest {
        useCase(BookSort.DATE_FINISHED_DESC, minRating = MinRatingFilter.EIGHT_PLUS).first()

        assertEquals(8, repository.lastRequestedMinRating)
    }

    @Test
    fun `the minimum rating defaults to ALL and keeps unrated books`() = runTest {
        val seeded = FakeBookRepository(
            seed = listOf(rated("r", 3, daysAgo = 1), rated("u", null, daysAgo = 2))
        )

        val result = GetBooksUseCase(seeded)(BookSort.DATE_FINISHED_DESC).first()

        assertNull(seeded.lastRequestedMinRating)
        assertEquals(listOf("r", "u"), result.map { it.id })
    }

    @Test
    fun `FIVE_PLUS keeps books rated 5 or more and hides unrated ones`() = runTest {
        val seeded = FakeBookRepository(
            seed = listOf(
                rated("3", 3, daysAgo = 1),
                rated("6", 6, daysAgo = 2),
                rated("9", 9, daysAgo = 3),
                rated("u", null, daysAgo = 4)
            )
        )

        val result = GetBooksUseCase(seeded)(
            BookSort.DATE_FINISHED_DESC,
            minRating = MinRatingFilter.FIVE_PLUS
        ).first()

        assertEquals(listOf("6", "9"), result.map { it.id })
    }

    @Test
    fun `EIGHT_PLUS keeps books rated 8 or more and hides unrated ones`() = runTest {
        val seeded = FakeBookRepository(
            seed = listOf(
                rated("7", 7, daysAgo = 1),
                rated("8", 8, daysAgo = 2),
                rated("10", 10, daysAgo = 3),
                rated("u", null, daysAgo = 4)
            )
        )

        val result = GetBooksUseCase(seeded)(
            BookSort.DATE_FINISHED_DESC,
            minRating = MinRatingFilter.EIGHT_PLUS
        ).first()

        assertEquals(listOf("8", "10"), result.map { it.id })
    }

    @Test
    fun `EIGHT_PLUS and LAST_MONTH narrow the results together`() = runTest {
        val seeded = FakeBookRepository(
            seed = listOf(
                rated("recent-high", 9, daysAgo = 5),
                rated("recent-low", 6, daysAgo = 6),
                rated("recent-unrated", null, daysAgo = 7),
                rated("old-high", 10, daysAgo = 45)
            )
        )

        val result = GetBooksUseCase(seeded, fixedClock)(
            BookSort.DATE_FINISHED_DESC,
            minRating = MinRatingFilter.EIGHT_PLUS,
            range = DateRangeFilter.LAST_MONTH
        ).first()

        assertEquals(listOf("recent-high"), result.map { it.id })
        assertEquals(8, seeded.lastRequestedMinRating)
        assertEquals(TODAY.minusDays(30).toEpochDay(), seeded.lastRequestedFromEpochDay)
    }

    @Test
    fun `a combination no book satisfies yields an empty list, not an error`() = runTest {
        val seeded = FakeBookRepository(
            seed = listOf(rated("recent-low", 6, daysAgo = 5), rated("old-high", 10, daysAgo = 45))
        )

        val result = GetBooksUseCase(seeded, fixedClock)(
            BookSort.DATE_FINISHED_DESC,
            minRating = MinRatingFilter.EIGHT_PLUS,
            range = DateRangeFilter.LAST_MONTH
        ).first()

        assertEquals(emptyList<Book>(), result)
    }

    @Test
    fun `ALL_TIME requests no date lower bound`() = runTest {
        useCase(
            BookSort.DATE_FINISHED_DESC,
            range = DateRangeFilter.ALL_TIME
        ).first()

        assertNull(repository.lastRequestedFromEpochDay)
    }

    @Test
    fun `LAST_MONTH resolves the exact 30-day lower bound`() = runTest {
        val fixedToday = LocalDate.of(2026, 3, 31)
        val clock = Clock.fixed(fixedToday.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)
        val useCaseWithFixedClock = GetBooksUseCase(repository, clock)

        useCaseWithFixedClock(
            BookSort.DATE_FINISHED_DESC,
            range = DateRangeFilter.LAST_MONTH
        ).first()

        assertEquals(LocalDate.of(2026, 3, 1).toEpochDay(), repository.lastRequestedFromEpochDay)
    }

    @Test
    fun `LAST_YEAR resolves the exact 365-day lower bound`() = runTest {
        val fixedToday = LocalDate.of(2026, 3, 31)
        val clock = Clock.fixed(fixedToday.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)
        val useCaseWithFixedClock = GetBooksUseCase(repository, clock)

        useCaseWithFixedClock(
            BookSort.DATE_FINISHED_DESC,
            range = DateRangeFilter.LAST_YEAR
        ).first()

        assertEquals(LocalDate.of(2025, 3, 31).toEpochDay(), repository.lastRequestedFromEpochDay)
    }

    @Test
    fun `emits books ordered with the string id tie-break`() = runTest {
        val sameDay = LocalDate.of(2026, 1, 10)
        fun book(id: String, title: String) = Book(
            id = id,
            title = title,
            author = "Author",
            coverUrl = null,
            rating = Rating(8),
            review = "",
            dateFinished = sameDay
        )
        val seeded = FakeBookRepository(
            seed = listOf(book("b", "Dune"), book("a", "Dune"), book("c", "Alpha"))
        )

        val result = GetBooksUseCase(seeded)(BookSort.DATE_FINISHED_DESC).first()

        assertEquals(listOf("c", "a", "b"), result.map { it.id })
    }

    /** want-to-read task 2b.3 (design D3, D6, S15, S16): the wishlist, oldest added first, null last. */
    @Test
    fun `the wishlist status returns only wishlist books oldest added first`() = runTest {
        val seeded = FakeBookRepository(
            seed = listOf(
                wish("pending", "Anansi", null),
                wish("tue", "Kindred", Instant.parse("2026-03-03T10:00:00Z")),
                rated("read", 9, daysAgo = 1),
                wish("mon", "Zami", Instant.parse("2026-03-02T10:00:00Z"))
            )
        )

        val result = GetBooksUseCase(seeded)(
            BookSort.RATING_DESC,
            minRating = MinRatingFilter.EIGHT_PLUS,
            range = DateRangeFilter.LAST_MONTH,
            status = EntryStatus.WISHLIST
        ).first()

        assertEquals(listOf("mon", "tue", "pending"), result.map { it.id })
        assertEquals(EntryStatus.WISHLIST, seeded.lastRequestedStatus)
    }

    @Test
    fun `the status defaults to finished`() = runTest {
        val seeded = FakeBookRepository(
            seed = listOf(rated("read", 9, daysAgo = 1), wish("w", "Kindred", null))
        )

        val result = GetBooksUseCase(seeded)(BookSort.DATE_FINISHED_DESC).first()

        assertEquals(listOf("read"), result.map { it.id })
        assertEquals(EntryStatus.FINISHED, seeded.lastRequestedStatus)
    }

    private fun wish(id: String, title: String, addedAt: Instant?) = Book(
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

    private val fixedClock: Clock =
        Clock.fixed(TODAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)

    private fun rated(id: String, rating: Int?, daysAgo: Long) = Book(
        id = id,
        title = "Book $id",
        author = "Author",
        coverUrl = null,
        rating = rating?.let(::Rating),
        review = "",
        dateFinished = TODAY.minusDays(daysAgo)
    )

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 3, 31)
    }
}

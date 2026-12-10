package com.librosleidos.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * D3 (design): the pure client-side filter and sort. Spec: cloud-book-sync
 * "Client-Side Filter and Sort" (filter and sort combined, tie-breaks, unrated
 * last), book-library "Sort Book List" and "Filter by Minimum Rating".
 */
class BookQueryTest {

    private fun book(
        id: String,
        title: String = "Title",
        rating: Int? = 8,
        date: LocalDate = LocalDate.of(2024, 1, 1)
    ) = Book(
        id = id,
        title = title,
        author = "Author",
        coverUrl = null,
        rating = rating?.let(::Rating),
        review = "",
        dateFinished = date
    )

    private fun ids(books: List<Book>) = books.map { it.id }

    @Test
    fun `sorts by date finished descending`() {
        val books = listOf(
            book("old", date = LocalDate.of(2020, 1, 1)),
            book("new", date = LocalDate.of(2024, 1, 1)),
            book("mid", date = LocalDate.of(2022, 1, 1))
        )

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, null, null)

        assertEquals(listOf("new", "mid", "old"), ids(result))
    }

    @Test
    fun `date ties are broken by title ascending then id ascending`() {
        val sameDate = LocalDate.of(2024, 5, 5)
        val books = listOf(
            book("c", title = "Dune", date = sameDate),
            book("b", title = "Dune", date = sameDate),
            book("a", title = "Zorro", date = sameDate),
            book("d", title = "Alpha", date = sameDate)
        )

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, null, null)

        assertEquals(listOf("d", "b", "c", "a"), ids(result))
    }

    @Test
    fun `sorts by rating highest first`() {
        val books =
            listOf(book("three", rating = 3), book("nine", rating = 9), book("six", rating = 6))

        val result = filterAndSort(books, BookSort.RATING_DESC, null, null)

        assertEquals(listOf("nine", "six", "three"), ids(result))
    }

    @Test
    fun `unrated books come after every rated book under the rating sort`() {
        val books = listOf(
            book("unrated", rating = null, date = LocalDate.of(2025, 6, 1)),
            book("five", rating = 5, date = LocalDate.of(2020, 1, 1)),
            book("eight", rating = 8, date = LocalDate.of(2021, 1, 1))
        )

        val result = filterAndSort(books, BookSort.RATING_DESC, null, null)

        assertEquals(listOf("eight", "five", "unrated"), ids(result))
    }

    @Test
    fun `equal ratings are ordered by date finished most recent first`() {
        val books = listOf(
            book("january", title = "A", rating = 7, date = LocalDate.of(2025, 1, 10)),
            book("march", title = "Z", rating = 7, date = LocalDate.of(2025, 3, 2))
        )

        val result = filterAndSort(books, BookSort.RATING_DESC, null, null)

        assertEquals(listOf("march", "january"), ids(result))
    }

    @Test
    fun `equal rating and date are ordered by title then id`() {
        val sameDate = LocalDate.of(2025, 2, 2)
        val books = listOf(
            book("z2", title = "Same", rating = 7, date = sameDate),
            book("z1", title = "Same", rating = 7, date = sameDate),
            book("a1", title = "Apple", rating = 7, date = sameDate),
            book("top", title = "Zzz", rating = 9, date = sameDate)
        )

        val result = filterAndSort(books, BookSort.RATING_DESC, null, null)

        assertEquals(listOf("top", "a1", "z1", "z2"), ids(result))
    }

    @Test
    fun `two unrated books are ordered by date finished most recent first`() {
        val books = listOf(
            book("older", title = "A", rating = null, date = LocalDate.of(2024, 1, 1)),
            book("newer", title = "Z", rating = null, date = LocalDate.of(2024, 6, 1)),
            book("rated", rating = 1, date = LocalDate.of(2020, 1, 1))
        )

        val result = filterAndSort(books, BookSort.RATING_DESC, null, null)

        assertEquals(listOf("rated", "newer", "older"), ids(result))
    }

    @Test
    fun `no minimum keeps rated and unrated books`() {
        val books = listOf(book("rated", rating = 2), book("unrated", rating = null))

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, null, null)

        assertEquals(setOf("rated", "unrated"), ids(result).toSet())
    }

    @Test
    fun `five plus keeps books rated five or more and hides unrated books`() {
        val books = listOf(
            book("three", rating = 3),
            book("six", rating = 6),
            book("nine", rating = 9),
            book("unrated", rating = null)
        )

        val result = filterAndSort(books, BookSort.RATING_DESC, 5, null)

        assertEquals(listOf("nine", "six"), ids(result))
    }

    @Test
    fun `eight plus keeps books rated eight or more and the boundary`() {
        val books = listOf(
            book("seven", rating = 7),
            book("eight", rating = 8),
            book("ten", rating = 10),
            book("unrated", rating = null)
        )

        val result = filterAndSort(books, BookSort.RATING_DESC, 8, null)

        assertEquals(listOf("ten", "eight"), ids(result))
    }

    @Test
    fun `minimum rating and date sort combine, unrated excluded`() {
        val books = listOf(
            book("two", rating = 2, date = LocalDate.of(2024, 4, 1)),
            book("six", rating = 6, date = LocalDate.of(2024, 1, 1)),
            book("nine", rating = 9, date = LocalDate.of(2024, 3, 1)),
            book("unrated", rating = null, date = LocalDate.of(2024, 5, 1))
        )

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, 5, null)

        assertEquals(listOf("nine", "six"), ids(result))
    }

    @Test
    fun `filters by date lower bound inclusive`() {
        val books = listOf(
            book("before", date = LocalDate.ofEpochDay(299)),
            book("edge", date = LocalDate.ofEpochDay(300)),
            book("after", date = LocalDate.ofEpochDay(400))
        )

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, null, 300L)

        assertEquals(listOf("after", "edge"), ids(result))
    }

    @Test
    fun `date range and minimum rating combine with AND`() {
        val books = listOf(
            book("oldHigh", rating = 10, date = LocalDate.ofEpochDay(10)),
            book("recentLow", rating = 4, date = LocalDate.ofEpochDay(300)),
            book("recentUnrated", rating = null, date = LocalDate.ofEpochDay(350)),
            book("recentHigh", rating = 9, date = LocalDate.ofEpochDay(400))
        )

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, 8, 60L)

        assertEquals(listOf("recentHigh"), ids(result))
    }

    @Test
    fun `identical date and title are fully ordered by id`() {
        val books = listOf(
            book("id-3", title = "Dune"),
            book("id-1", title = "Dune"),
            book("id-2", title = "Dune")
        )

        val byDate = filterAndSort(books, BookSort.DATE_FINISHED_DESC, null, null)
        val byRating = filterAndSort(books, BookSort.RATING_DESC, null, null)

        assertEquals(listOf("id-1", "id-2", "id-3"), ids(byDate))
        assertEquals(listOf("id-1", "id-2", "id-3"), ids(byRating))
    }

    @Test
    fun `an empty list stays empty and a filter that excludes everything returns empty`() {
        val empty = filterAndSort(emptyList(), BookSort.RATING_DESC, null, null)
        val excluded =
            filterAndSort(listOf(book("a", rating = 2)), BookSort.RATING_DESC, 8, null)

        assertEquals(emptyList<Book>(), empty)
        assertEquals(emptyList<Book>(), excluded)
    }
}

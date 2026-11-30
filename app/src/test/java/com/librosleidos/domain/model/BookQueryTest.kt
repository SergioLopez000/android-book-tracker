package com.librosleidos.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * D3 (design): the pure client-side filter and sort. Spec: "Client-Side
 * Filter and Sort" (tie-break by title ascending, then id ascending) and
 * "List Read Books".
 */
class BookQueryTest {

    private fun book(
        id: String,
        title: String = "Title",
        rating: Float = 4.0f,
        date: LocalDate = LocalDate.of(2024, 1, 1)
    ) = Book(
        id = id,
        title = title,
        author = "Author",
        coverUrl = null,
        rating = Rating(rating),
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

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, 0f, null)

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

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, 0f, null)

        assertEquals(listOf("d", "b", "c", "a"), ids(result))
    }

    @Test
    fun `sorts by rating descending`() {
        val books = listOf(
            book("low", rating = 2.0f),
            book("high", rating = 5.0f),
            book("mid", rating = 3.5f)
        )

        val result = filterAndSort(books, BookSort.RATING_DESC, 0f, null)

        assertEquals(listOf("high", "mid", "low"), ids(result))
    }

    @Test
    fun `rating ties are broken by title ascending then id ascending`() {
        val books = listOf(
            book("z2", title = "Same", rating = 4.0f),
            book("z1", title = "Same", rating = 4.0f),
            book("a1", title = "Apple", rating = 4.0f),
            book("top", title = "Zzz", rating = 5.0f)
        )

        val result = filterAndSort(books, BookSort.RATING_DESC, 0f, null)

        assertEquals(listOf("top", "a1", "z1", "z2"), ids(result))
    }

    @Test
    fun `filters out books below the minimum rating and keeps the boundary`() {
        val books = listOf(
            book("below", rating = 2.0f),
            book("edge", rating = 3.5f),
            book("above", rating = 5.0f)
        )

        val result = filterAndSort(books, BookSort.RATING_DESC, 3.5f, null)

        assertEquals(listOf("above", "edge"), ids(result))
    }

    @Test
    fun `filters by date lower bound inclusive`() {
        val books = listOf(
            book("before", date = LocalDate.ofEpochDay(299)),
            book("edge", date = LocalDate.ofEpochDay(300)),
            book("after", date = LocalDate.ofEpochDay(400))
        )

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, 0f, 300L)

        assertEquals(listOf("after", "edge"), ids(result))
    }

    @Test
    fun `date range and minimum rating combine with AND`() {
        val books = listOf(
            book("oldHigh", rating = 5.0f, date = LocalDate.ofEpochDay(10)),
            book("recentLow", rating = 2.0f, date = LocalDate.ofEpochDay(300)),
            book("recentHigh", rating = 4.5f, date = LocalDate.ofEpochDay(400))
        )

        val result = filterAndSort(books, BookSort.DATE_FINISHED_DESC, 3.5f, 60L)

        assertEquals(listOf("recentHigh"), ids(result))
    }

    @Test
    fun `identical date and title are fully ordered by id`() {
        val books = listOf(
            book("id-3", title = "Dune"),
            book("id-1", title = "Dune"),
            book("id-2", title = "Dune")
        )

        val byDate = filterAndSort(books, BookSort.DATE_FINISHED_DESC, 0f, null)
        val byRating = filterAndSort(books, BookSort.RATING_DESC, 0f, null)

        assertEquals(listOf("id-1", "id-2", "id-3"), ids(byDate))
        assertEquals(listOf("id-1", "id-2", "id-3"), ids(byRating))
    }

    @Test
    fun `an empty list stays empty and a filter that excludes everything returns empty`() {
        val empty = filterAndSort(emptyList(), BookSort.RATING_DESC, 0f, null)
        val excluded =
            filterAndSort(listOf(book("a", rating = 1.0f)), BookSort.RATING_DESC, 4.0f, null)

        assertEquals(emptyList<Book>(), empty)
        assertEquals(emptyList<Book>(), excluded)
    }
}

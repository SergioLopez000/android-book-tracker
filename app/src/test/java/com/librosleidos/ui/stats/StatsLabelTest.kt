package com.librosleidos.ui.stats

import org.junit.Assert.assertEquals
import org.junit.Test

/** Reading-stats task 2.1. Spec: library-statistics "Statistics Accessibility" (S6). */
class StatsLabelTest {

    @Test
    fun `plural books`() {
        assertEquals("2024: 12 books", statsLabel(StatsCopy.BOOKS, 2024, 12))
    }

    @Test
    fun `singular book`() {
        assertEquals("2023: 1 book", statsLabel(StatsCopy.BOOKS, 2023, 1))
    }

    @Test
    fun `plural movies`() {
        assertEquals("2024: 3 movies", statsLabel(StatsCopy.MOVIES, 2024, 3))
    }

    @Test
    fun `singular movie`() {
        assertEquals("2020: 1 movie", statsLabel(StatsCopy.MOVIES, 2020, 1))
    }

    @Test
    fun `section copy`() {
        assertEquals("Book statistics", StatsCopy.BOOKS.title)
        assertEquals("Movie statistics", StatsCopy.MOVIES.title)
        assertEquals(
            "No books to count yet. Add one to see your statistics.",
            StatsCopy.BOOKS.emptyMessage
        )
        assertEquals(
            "No movies to count yet. Add one to see your statistics.",
            StatsCopy.MOVIES.emptyMessage
        )
    }
}

package com.librosleidos.ui.stats

import org.junit.Assert.assertEquals
import org.junit.Test

/** Reading-stats task 2.3. Spec: library-statistics "Statistics Tags". */
class StatsTagsTest {

    @Test
    fun `book tags`() {
        val tags = StatsTags("book_stats")
        assertEquals("book_stats", tags.list)
        assertEquals("book_stats_loading", tags.loading)
        assertEquals("book_stats_empty_state", tags.emptyState)
        assertEquals("book_stats_back_button", tags.backButton)
        assertEquals("book_stats_row_2024", tags.row(2024))
        assertEquals("book_stats_bar_2024", tags.bar(2024))
        assertEquals("book_stats_count_2024", tags.count(2024))
    }

    @Test
    fun `movie tags`() {
        val tags = StatsTags.MOVIES
        assertEquals("movie_stats", tags.list)
        assertEquals("movie_stats_loading", tags.loading)
        assertEquals("movie_stats_empty_state", tags.emptyState)
        assertEquals("movie_stats_back_button", tags.backButton)
        assertEquals("movie_stats_row_2023", tags.row(2023))
        assertEquals("movie_stats_bar_2023", tags.bar(2023))
        assertEquals("movie_stats_count_2023", tags.count(2023))
        assertEquals("book_stats", StatsTags.BOOKS.list)
    }
}

package com.librosleidos.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * movies-section task 3.1 (design D1, D2): the shared filter, sort and search
 * work over [Movie], reading the date watched and the title and director.
 * Spec: movie-library "Sort Movies" and "Search Movies".
 */
class MovieQueryTest {

    private fun movie(
        id: String,
        title: String = "Title",
        director: String = "",
        year: Int? = null,
        rating: Int? = 8,
        watched: LocalDate = LocalDate.of(2025, 1, 1),
        review: String = ""
    ) = Movie(id, title, director, year, rating?.let(::Rating), review, watched)

    private fun ids(movies: List<Movie>) = movies.map { it.id }

    @Test
    fun `default date sort orders movies by date watched newest first`() {
        val movies = listOf(
            movie("jan", watched = LocalDate.of(2025, 1, 10)),
            movie("mar", watched = LocalDate.of(2025, 3, 2)),
            movie("feb", watched = LocalDate.of(2025, 2, 1))
        )

        val result = filterAndSort(movies, BookSort.DATE_FINISHED_DESC, null, null)

        assertEquals(listOf("mar", "feb", "jan"), ids(result))
    }

    @Test
    fun `rating sort puts higher ratings first and unrated movies last`() {
        val movies = listOf(
            movie("three", rating = 3),
            movie("unrated", rating = null),
            movie("nine", rating = 9),
            movie("six", rating = 6)
        )

        val result = filterAndSort(movies, BookSort.RATING_DESC, null, null)

        assertEquals(listOf("nine", "six", "three", "unrated"), ids(result))
    }

    @Test
    fun `equal ratings are ordered by date watched newest first`() {
        val movies = listOf(
            movie("jan", rating = 7, watched = LocalDate.of(2025, 1, 10)),
            movie("mar", rating = 7, watched = LocalDate.of(2025, 3, 2))
        )

        val result = filterAndSort(movies, BookSort.RATING_DESC, null, null)

        assertEquals(listOf("mar", "jan"), ids(result))
    }

    @Test
    fun `date range bound reads the date watched`() {
        val movies = listOf(
            movie("old", watched = LocalDate.of(2025, 1, 1)),
            movie("new", watched = LocalDate.of(2025, 2, 1))
        )
        val from = LocalDate.of(2025, 1, 15).toEpochDay()

        val result = filterAndSort(movies, BookSort.DATE_FINISHED_DESC, null, from)

        assertEquals(listOf("new"), ids(result))
    }

    @Test
    fun `search matches the director case-insensitively`() {
        val movies = listOf(
            movie("dune", title = "Dune", director = "Denis Villeneuve"),
            movie("past", title = "Past Lives", director = "Celine Song")
        )

        assertEquals(listOf("dune"), ids(searchEntries(movies, "villeneuve")))
    }

    @Test
    fun `search matches the title ignoring accents and case`() {
        val movies = listOf(movie("amelie", title = "Amélie", director = "Jean-Pierre Jeunet"))

        assertEquals(listOf("amelie"), ids(searchEntries(movies, "AMELIE")))
    }

    @Test
    fun `search does not read the year`() {
        val movies =
            listOf(movie("past", title = "Past Lives", director = "Celine Song", year = 2023))

        assertTrue(searchEntries(movies, "2023").isEmpty())
    }

    @Test
    fun `search does not read the review`() {
        val movies = listOf(movie("past", title = "Past Lives", review = "Quiet and precise."))

        assertTrue(searchEntries(movies, "quiet").isEmpty())
    }

    @Test
    fun `movie exposes the date watched and title and director as entry fields`() {
        val watched = LocalDate.of(2025, 2, 22)
        val entry: LoggedEntry =
            movie("m", title = "Past Lives", director = "Celine Song", watched = watched)

        assertEquals(watched, entry.loggedOn)
        assertEquals(listOf("Past Lives", "Celine Song"), entry.searchFields)
    }
}

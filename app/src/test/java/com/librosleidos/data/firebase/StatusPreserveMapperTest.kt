package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * want-to-read slice 2a regression tests (design D7, D8; S11): a stored
 * document without `status` reads as a finished entry without date added, and
 * a finished entry is written with exactly the pre-change field set, never
 * `status` or `addedAt`.
 */
class StatusPreserveMapperTest {

    private val marker = Any()
    private val day = LocalDate.of(2024, 3, 15)
    private val poster = "https://image.tmdb.org/t/p/w185/abc_1-2.jpg"

    @Test
    fun `a stored book without status reads as finished without date added`() {
        val stored = mapOf<String, Any?>(
            "title" to "Dune",
            "author" to "Frank Herbert",
            "coverUrl" to null,
            "rating" to 9L,
            "review" to "",
            "dateFinishedEpochDay" to day.toEpochDay()
        )

        val book = stored.toBookDto()!!.toDomain("b1")

        assertEquals(EntryStatus.FINISHED, book.status)
        assertNull(book.addedAt)
    }

    @Test
    fun `a stored movie without status reads as finished without date added`() {
        val stored = mapOf<String, Any?>(
            "title" to "Dune",
            "director" to "Denis Villeneuve",
            "year" to 2021L,
            "rating" to 9L,
            "review" to "",
            "dateWatchedEpochDay" to day.toEpochDay()
        )

        val movie = stored.toMovieDto()!!.toDomain("m1")

        assertEquals(EntryStatus.FINISHED, movie.status)
        assertNull(movie.addedAt)
    }

    @Test
    fun `a finished book is written with exactly the pre-change fields`() {
        val book = Book(
            id = "b1",
            title = "Dune",
            author = "Frank Herbert",
            coverUrl = "https://example.com/dune.jpg",
            rating = Rating(9),
            review = "Excellent",
            dateFinished = day
        )

        assertEquals(
            mapOf(
                "title" to "Dune",
                "author" to "Frank Herbert",
                "coverUrl" to "https://example.com/dune.jpg",
                "rating" to 9L,
                "review" to "Excellent",
                "dateFinishedEpochDay" to day.toEpochDay(),
                "updatedAt" to marker
            ),
            book.toDto().toFields(marker)
        )
    }

    @Test
    fun `a finished movie is written with exactly the pre-change fields`() {
        val movie = Movie(
            id = "m1",
            title = "Dune",
            director = "Denis Villeneuve",
            year = 2021,
            rating = Rating(9),
            review = "Excellent",
            dateWatched = day,
            posterUrl = poster
        )

        assertEquals(
            mapOf(
                "title" to "Dune",
                "director" to "Denis Villeneuve",
                "year" to 2021L,
                "rating" to 9L,
                "review" to "Excellent",
                "dateWatchedEpochDay" to day.toEpochDay(),
                "posterUrl" to poster,
                "updatedAt" to marker
            ),
            movie.toDto().toFields(marker)
        )
    }
}

package com.librosleidos.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * want-to-read slice 2a regression tests (design D2, D4): a wishlist entry's
 * review must be empty, not merely blank; `copy` re-runs the invariants; the
 * year count ignores an entry without a date. Spec: book-entry "Book Status",
 * movie-entry "Movie Status", library-statistics "Per-Year Count".
 */
class StatusPreserveTest {

    private val blankReviews = listOf(" ", "\t", "\n")

    private fun wishlistBook(review: String = "") = Book(
        id = "b1",
        title = "Kindred",
        author = "Octavia E. Butler",
        coverUrl = null,
        rating = null,
        review = review,
        dateFinished = null,
        status = EntryStatus.WISHLIST
    )

    private fun wishlistMovie(review: String) = Movie(
        id = "m1",
        title = "Dune",
        director = "Denis Villeneuve",
        year = 2021,
        rating = null,
        review = review,
        dateWatched = null,
        status = EntryStatus.WISHLIST
    )

    @Test
    fun `a wishlist book or movie with a blank review is rejected`() {
        for (review in blankReviews) {
            assertThrows(IllegalArgumentException::class.java) { wishlistBook(review) }
            assertThrows(IllegalArgumentException::class.java) { wishlistMovie(review) }
        }
    }

    @Test
    fun `the year count holds only finished entries`() {
        val finished = Book(
            id = "b2",
            title = "Dune",
            author = "Frank Herbert",
            coverUrl = null,
            rating = Rating(9),
            review = "",
            dateFinished = LocalDate.of(2024, 5, 1)
        )

        assertEquals(listOf(YearCount(2024, 1)), countByYear(listOf(finished, wishlistBook())))
    }

    @Test
    fun `copying a finished book to the wishlist keeping its fields is rejected`() {
        val finished = Book(
            id = "b3",
            title = "Dune",
            author = "Frank Herbert",
            coverUrl = null,
            rating = Rating(9),
            review = "Excellent",
            dateFinished = LocalDate.of(2024, 5, 1)
        )

        assertThrows(IllegalArgumentException::class.java) {
            finished.copy(status = EntryStatus.WISHLIST)
        }
    }
}

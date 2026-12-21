package com.librosleidos.domain.model

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * want-to-read task 2a.1 (design D1, D2). Spec: book-entry "Book Status",
 * movie-entry "Movie Status" (S1, S3, S4, S11, S15): a finished entry has a
 * date and no date added; a wishlist entry has no date, rating or comment and
 * may lack its date added until the server stamps it. Existing constructors
 * keep compiling and mean a finished entry.
 */
class EntryInvariantsTest {

    private val date = LocalDate.of(2026, 3, 1)
    private val added = Instant.parse("2026-03-01T10:00:00Z")

    private fun book(
        dateFinished: LocalDate? = null,
        rating: Rating? = null,
        review: String = "",
        status: EntryStatus = EntryStatus.WISHLIST,
        addedAt: Instant? = null
    ) = Book(
        "b1",
        "Kindred",
        "Octavia E. Butler",
        null,
        rating,
        review,
        dateFinished,
        status,
        addedAt
    )

    private fun movie(
        dateWatched: LocalDate? = null,
        rating: Rating? = null,
        review: String = "",
        status: EntryStatus = EntryStatus.WISHLIST,
        addedAt: Instant? = null
    ) = Movie(
        "m1",
        "Dune",
        "Denis Villeneuve",
        2021,
        rating,
        review,
        dateWatched,
        null,
        status,
        addedAt
    )

    @Test
    fun `existing constructors build a finished entry without date added`() {
        val book = Book("b1", "Kindred", "Octavia E. Butler", null, Rating(8), "Great", date)
        val movie = Movie("m1", "Dune", "Denis Villeneuve", 2021, Rating(9), "Great", date)
        val poster = Movie("m2", "Arrival", "", null, null, "", date, posterUrl = null)

        assertEquals(EntryStatus.FINISHED, book.status)
        assertNull(book.addedAt)
        assertEquals(date, book.loggedOn)
        assertEquals(EntryStatus.FINISHED, movie.status)
        assertNull(movie.addedAt)
        assertEquals(date, movie.loggedOn)
        assertEquals(EntryStatus.FINISHED, poster.status)
    }

    @Test
    fun `a finished entry without a date is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            book(status = EntryStatus.FINISHED)
        }
        assertThrows(IllegalArgumentException::class.java) {
            movie(status = EntryStatus.FINISHED)
        }
    }

    @Test
    fun `a finished entry with a date added is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            book(dateFinished = date, status = EntryStatus.FINISHED, addedAt = added)
        }
        assertThrows(IllegalArgumentException::class.java) {
            movie(dateWatched = date, status = EntryStatus.FINISHED, addedAt = added)
        }
    }

    @Test
    fun `a wishlist entry with a date is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { book(dateFinished = date) }
        assertThrows(IllegalArgumentException::class.java) { movie(dateWatched = date) }
    }

    @Test
    fun `a wishlist entry with a rating is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { book(rating = Rating(7)) }
        assertThrows(IllegalArgumentException::class.java) { movie(rating = Rating(7)) }
    }

    @Test
    fun `a wishlist entry with a non-empty comment is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { book(review = "Great") }
        assertThrows(IllegalArgumentException::class.java) { movie(review = "Great") }
        assertThrows(IllegalArgumentException::class.java) { book(review = " ") }
    }

    @Test
    fun `a wishlist entry with only a title is valid, with or without a date added`() {
        val pending = book()
        val stamped = book(addedAt = added)
        val pendingMovie = movie()
        val stampedMovie = movie(addedAt = added)

        assertEquals(EntryStatus.WISHLIST, pending.status)
        assertNull(pending.addedAt)
        assertNull(pending.loggedOn)
        assertEquals(added, stamped.addedAt)
        assertEquals(EntryStatus.WISHLIST, pendingMovie.status)
        assertNull(pendingMovie.loggedOn)
        assertEquals(added, stampedMovie.addedAt)
    }
}

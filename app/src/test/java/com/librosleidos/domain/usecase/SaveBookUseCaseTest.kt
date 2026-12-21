package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Rating
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Design D2 (SaveBookUseCase — non-blank title, optional Rating 1..10,
 * `dateFinished` not future). Spec: "Add Book Manually", book-entry
 * "Optional Rating", "Validate 1–10 Rating", "Allow Duplicate Titles".
 *
 * [SaveBookUseCase] accepts a raw [SaveBookRequest] rather than a [Book][
 * com.librosleidos.domain.model.Book] directly: `Book.rating` is a
 * validated [Rating][com.librosleidos.domain.model.Rating] that cannot
 * represent an invalid value, so the use case itself must own turning a raw
 * `Int?` rating into either a persisted book or a rejection reason.
 */
class SaveBookUseCaseTest {

    private val repository = FakeBookRepository()
    private var counter = 0
    private val useCase = SaveBookUseCase(repository, newId = { "generated-${++counter}" })
    private val today = LocalDate.now()

    private fun validRequest(
        title: String = "Dune",
        author: String = "Frank Herbert",
        rating: Int? = 9,
        dateFinished: LocalDate = today
    ) = SaveBookRequest(
        title = title,
        author = author,
        rating = rating,
        dateFinished = dateFinished
    )

    @Test
    fun `saves a valid book and returns its id`() = runTest {
        val outcome = useCase(validRequest())

        assertTrue(outcome is SaveBookOutcome.Saved)
        val savedId = (outcome as SaveBookOutcome.Saved).id
        assertEquals("generated-1", savedId)
        assertEquals("Dune", repository.findById(savedId)?.title)
    }

    @Test
    fun `editing keeps the existing id and does not generate a new one`() = runTest {
        useCase(validRequest())

        val outcome = useCase(validRequest(title = "Dune Messiah").copy(id = "generated-1"))

        assertEquals(SaveBookOutcome.Saved("generated-1"), outcome)
        assertEquals("Dune Messiah", repository.findById("generated-1")?.title)
        assertNull(repository.findById("generated-2"))
    }

    @Test
    fun `two saves with the same title produce two distinct ids`() = runTest {
        val first = useCase(validRequest()) as SaveBookOutcome.Saved
        val second = useCase(validRequest()) as SaveBookOutcome.Saved

        assertNotEquals(first.id, second.id)
        assertEquals("Dune", repository.findById(first.id)?.title)
        assertEquals("Dune", repository.findById(second.id)?.title)
    }

    @Test
    fun `default id generator yields a non-empty UUID string`() = runTest {
        val outcome = SaveBookUseCase(repository)(validRequest()) as SaveBookOutcome.Saved

        assertEquals(outcome.id, UUID.fromString(outcome.id).toString())
    }

    @Test
    fun `rejects a blank title`() = runTest {
        val outcome = useCase(validRequest(title = "   "))

        assertEquals(SaveBookOutcome.Rejected(SaveBookRejection.BLANK_TITLE), outcome)
    }

    @Test
    fun `saves a new book without a rating as unrated`() = runTest {
        val outcome = useCase(validRequest(rating = null))

        assertEquals(SaveBookOutcome.Saved("generated-1"), outcome)
        val stored = repository.findById("generated-1")
        assertEquals("Dune", stored?.title)
        assertNull(stored?.rating)
    }

    @Test
    fun `saves rating 7 as Rating 7`() = runTest {
        val outcome = useCase(validRequest(rating = 7))

        assertEquals(SaveBookOutcome.Saved("generated-1"), outcome)
        assertEquals(Rating(7), repository.findById("generated-1")?.rating)
    }

    @Test
    fun `accepts the boundary ratings 1 and 10`() = runTest {
        assertEquals(SaveBookOutcome.Saved("generated-1"), useCase(validRequest(rating = 1)))
        assertEquals(SaveBookOutcome.Saved("generated-2"), useCase(validRequest(rating = 10)))

        assertEquals(Rating(1), repository.findById("generated-1")?.rating)
        assertEquals(Rating(10), repository.findById("generated-2")?.rating)
    }

    @Test
    fun `rejects rating 0 and 11 and persists nothing`() = runTest {
        val zero = useCase(validRequest(rating = 0))
        val eleven = useCase(validRequest(rating = 11))

        assertEquals(SaveBookOutcome.Rejected(SaveBookRejection.INVALID_RATING), zero)
        assertEquals(SaveBookOutcome.Rejected(SaveBookRejection.INVALID_RATING), eleven)
        val stored = repository.observe(BookSort.DATE_FINISHED_DESC, null, null).first()
        assertEquals(emptyList<Any>(), stored)
    }

    @Test
    fun `clearing the rating of a rated book on edit stores it unrated`() = runTest {
        useCase(validRequest(rating = 7))

        val outcome = useCase(validRequest(rating = null).copy(id = "generated-1"))

        assertEquals(SaveBookOutcome.Saved("generated-1"), outcome)
        assertNull(repository.findById("generated-1")?.rating)
    }

    @Test
    fun `a blank title wins over an invalid rating and an invalid rating over a future date`() =
        runTest {
            val blankAndInvalid = useCase(validRequest(title = " ", rating = 0))
            val invalidAndFuture =
                useCase(validRequest(rating = 11, dateFinished = today.plusDays(1)))

            assertEquals(SaveBookOutcome.Rejected(SaveBookRejection.BLANK_TITLE), blankAndInvalid)
            assertEquals(
                SaveBookOutcome.Rejected(SaveBookRejection.INVALID_RATING),
                invalidAndFuture
            )
        }

    @Test
    fun `rejects a future date finished`() = runTest {
        val outcome = useCase(validRequest(dateFinished = today.plusDays(1)))

        assertEquals(SaveBookOutcome.Rejected(SaveBookRejection.FUTURE_DATE_FINISHED), outcome)
    }

    @Test
    fun `does not persist a book when rejected`() = runTest {
        useCase(validRequest(title = ""))

        assertNull(repository.findById("generated-1"))
    }

    @Test
    fun `allows saving a second book with a duplicate title`() = runTest {
        useCase(validRequest(dateFinished = today.minusDays(10)))

        val second = useCase(validRequest(dateFinished = today))

        assertTrue(second is SaveBookOutcome.Saved)
    }

    // want-to-read slice 3 (design D5; spec book-entry "Book Status", shared-book-lists "Only
    // Finished Entries in Lists"). The clock is fixed in the past, so a future-date rejection
    // below can only come from the injected clock, never from the system one.

    private val fixedToday = LocalDate.of(2020, 1, 10)
    private val clock =
        Clock.fixed(fixedToday.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val statusUseCase =
        SaveBookUseCase(repository, newId = { "generated-${++counter}" }, clock = clock)
    private val listUseCase = SaveBookUseCase(
        repository,
        newId = { "generated-${++counter}" },
        clock = clock,
        allowWishlist = false
    )
    private val added = Instant.parse("2026-03-01T10:00:00.123456Z")

    private fun wishlistRequest(
        title: String = "Kindred",
        rating: Int? = null,
        review: String = "",
        dateFinished: LocalDate? = null,
        addedAt: Instant? = null
    ) = SaveBookRequest(
        title = title,
        author = "Octavia E. Butler",
        rating = rating,
        review = review,
        dateFinished = dateFinished,
        status = EntryStatus.WISHLIST,
        addedAt = addedAt
    )

    private fun rejected(reason: SaveBookRejection) = SaveBookOutcome.Rejected(reason)

    private suspend fun assertNothingStored() {
        assertEquals(0, repository.saveCount)
        for (status in EntryStatus.entries) {
            val stored = repository.observe(BookSort.DATE_FINISHED_DESC, null, null, status).first()
            assertEquals(emptyList<Book>(), stored)
        }
    }

    private fun kindred(review: String = "", addedAt: Instant? = null) = Book(
        id = "generated-1",
        title = "Kindred",
        author = "Octavia E. Butler",
        coverUrl = null,
        rating = null,
        review = review,
        dateFinished = null,
        status = EntryStatus.WISHLIST,
        addedAt = addedAt
    )

    @Test
    fun `a wishlist request with a rating, a date or a comment is rejected and stores nothing`() =
        runTest {
            val hasFields = rejected(SaveBookRejection.WISHLIST_HAS_FINISHED_FIELDS)

            assertEquals(hasFields, statusUseCase(wishlistRequest(rating = 7)))
            assertEquals(hasFields, statusUseCase(wishlistRequest(dateFinished = fixedToday)))
            assertEquals(hasFields, statusUseCase(wishlistRequest(review = "Great")))
            assertEquals(hasFields, statusUseCase(wishlistRequest(review = " Great ")))
            assertNothingStored()
        }

    @Test
    fun `a wishlist book is saved without date, rating or comment and unstamped`() = runTest {
        val outcome = statusUseCase(wishlistRequest())

        assertEquals(SaveBookOutcome.Saved("generated-1"), outcome)
        assertEquals(kindred(), repository.findById("generated-1"))
    }

    @Test
    fun `a wishlist edit keeps the date added of the request`() = runTest {
        val outcome = statusUseCase(wishlistRequest(addedAt = added))

        assertEquals(SaveBookOutcome.Saved("generated-1"), outcome)
        assertEquals(kindred(addedAt = added), repository.findById("generated-1"))
    }

    /**
     * Carry-over A1: D5 rejects only a non-blank comment, so a whitespace-only comment carries no
     * comment and is normalized to "" (never reaching the `review.isEmpty()` invariant of [Book]).
     */
    @Test
    fun `a whitespace-only comment on a wishlist book is saved as no comment`() = runTest {
        val blank = statusUseCase(wishlistRequest(review = " "))
        assertEquals(SaveBookOutcome.Saved("generated-1"), blank)
        assertEquals(kindred(), repository.findById("generated-1"))

        val tab = wishlistRequest(review = "\t").copy(id = "generated-1")
        assertEquals(SaveBookOutcome.Saved("generated-1"), statusUseCase(tab))
        assertEquals(kindred(), repository.findById("generated-1"))
    }

    @Test
    fun `a finished request drops the date added it carries`() = runTest {
        val request = validRequest(dateFinished = fixedToday).copy(addedAt = added)

        assertEquals(SaveBookOutcome.Saved("generated-1"), statusUseCase(request))

        val stored = repository.findById("generated-1")
        assertEquals(EntryStatus.FINISHED, stored?.status)
        assertNull(stored?.addedAt)
        assertEquals(fixedToday, stored?.dateFinished)
    }

    @Test
    fun `a finished request without a date is rejected and stores nothing`() = runTest {
        val outcome = statusUseCase(validRequest().copy(dateFinished = null))

        assertEquals(rejected(SaveBookRejection.MISSING_DATE_FINISHED), outcome)
        assertNothingStored()
    }

    @Test
    fun `the future date check uses the injected clock`() = runTest {
        val tomorrow = validRequest(dateFinished = fixedToday.plusDays(1))

        assertEquals(rejected(SaveBookRejection.FUTURE_DATE_FINISHED), statusUseCase(tomorrow))
        assertNothingStored()
    }

    @Test
    fun `a list use case rejects the wishlist and still saves finished books`() = runTest {
        val wishlist = listUseCase(wishlistRequest())
        assertEquals(rejected(SaveBookRejection.WISHLIST_NOT_ALLOWED), wishlist)
        assertNothingStored()

        val finished = listUseCase(validRequest(dateFinished = fixedToday))

        assertEquals(SaveBookOutcome.Saved("generated-1"), finished)
        assertEquals(EntryStatus.FINISHED, repository.findById("generated-1")?.status)
    }

    @Test
    fun `rejections run title, then status rules, then rating, then date`() = runTest {
        val everything = wishlistRequest(title = " ", rating = 0, review = "Great")

        assertEquals(rejected(SaveBookRejection.BLANK_TITLE), listUseCase(everything))
        assertEquals(
            rejected(SaveBookRejection.WISHLIST_NOT_ALLOWED),
            listUseCase(everything.copy(title = "Kindred"))
        )
        assertEquals(
            rejected(SaveBookRejection.WISHLIST_HAS_FINISHED_FIELDS),
            statusUseCase(everything.copy(title = "Kindred"))
        )
        val finishedNoDate = validRequest(rating = 11).copy(dateFinished = null)
        assertEquals(rejected(SaveBookRejection.INVALID_RATING), statusUseCase(finishedNoDate))
        assertEquals(
            rejected(SaveBookRejection.MISSING_DATE_FINISHED),
            statusUseCase(finishedNoDate.copy(rating = 7))
        )
        assertNothingStored()
    }
}

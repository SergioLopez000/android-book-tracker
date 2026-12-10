package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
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
        val stored = repository.observeBooks(BookSort.DATE_FINISHED_DESC, null, null).first()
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
}

package com.librosleidos.data.firebase

import app.cash.turbine.test
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Rating
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Specs cloud-book-sync "Offline Read and Non-Blocking Write", "Last-Write-Wins",
 * "Client-Side Filter and Sort", "Storage Behind a Port"; design D3, D4. Runs on
 * the JVM against [FakeBooksRemote].
 */
class FirestoreBookRepositoryTest {

    private val remote = FakeBooksRemote()
    private val failures = mutableListOf<Pair<String, Throwable>>()
    private val repository = FirestoreBookRepository(remote, "users/u1/books") { id, error ->
        failures += id to error
    }

    private fun book(
        id: String,
        title: String = "Title $id",
        rating: Int? = 6,
        finished: LocalDate = LocalDate.of(2024, 1, 1)
    ) = Book(id, title, "Author", null, rating?.let(::Rating), "", finished)

    private val all = BookSort.DATE_FINISHED_DESC

    @Test
    fun `observe emits the stored books through filterAndSort`() = runTest {
        repository.save(book("a", rating = 4, finished = LocalDate.of(2024, 1, 1)))
        repository.save(book("b", rating = 8, finished = LocalDate.of(2024, 3, 1)))
        repository.save(book("c", rating = 10, finished = LocalDate.of(2024, 2, 1)))

        repository.observeBooks(BookSort.DATE_FINISHED_DESC, null, null).test {
            assertEquals(listOf("b", "c", "a"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
        repository.observeBooks(BookSort.RATING_DESC, 7, null).test {
            assertEquals(listOf("c", "b"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observe breaks ties by title then id`() = runTest {
        repository.save(book("2", title = "Same"))
        repository.save(book("1", title = "Same"))
        repository.save(book("3", title = "Alpha"))

        repository.observeBooks(all, null, null).test {
            assertEquals(listOf("3", "1", "2"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observe emits again when a book changes`() = runTest {
        repository.observeBooks(all, null, null).test {
            assertEquals(emptyList<Book>(), awaitItem())
            repository.save(book("a"))
            assertEquals(listOf("a"), awaitItem().map { it.id })
            repository.delete("a")
            assertEquals(emptyList<Book>(), awaitItem())
        }
    }

    @Test
    fun `a book stored in another collection is not visible`() = runTest {
        FirestoreBookRepository(remote, "users/u2/books") { _, _ -> }.save(book("theirs"))
        repository.save(book("mine"))

        repository.observeBooks(all, null, null).test {
            assertEquals(listOf("mine"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(repository.findById("theirs"))
    }

    @Test
    fun `a malformed document is skipped and the rest still shows`() = runTest {
        remote.set("users/u1/books", "bad", BookDto("T", "A", null, 0L, "", 0L)) {}
        repository.save(book("good"))

        repository.observeBooks(all, null, null).test {
            assertEquals(listOf("good"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `books with a stored rating of 0 or 11 are skipped and a valid one is shown`() = runTest {
        remote.set("users/u1/books", "zero", BookDto("T", "A", null, 0L, "", 0L)) {}
        remote.set("users/u1/books", "eleven", BookDto("T", "A", null, 11L, "", 0L)) {}
        repository.save(book("good", rating = 10))
        repository.save(book("unrated", rating = null))

        repository.observeBooks(all, null, null).test {
            assertEquals(setOf("good", "unrated"), awaitItem().map { it.id }.toSet())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `saving a rated book again without a rating removes the stored field`() = runTest {
        repository.save(book("a", rating = 7))
        assertEquals(7L, remote.storedFields("users/u1/books", "a")?.get("rating"))

        repository.save(book("a", rating = null))

        assertEquals(false, remote.storedFields("users/u1/books", "a")!!.containsKey("rating"))
        assertNull(repository.findById("a")?.rating)
    }

    @Test
    fun `findById returns the stored book or null`() = runTest {
        val saved = book("a", title = "Dune")
        repository.save(saved)

        assertEquals(saved, repository.findById("a"))
        assertNull(repository.findById("missing"))
    }

    @Test
    fun `save returns while the acknowledgement is still pending`() = runTest {
        repository.save(book("a"))

        assertEquals(1, remote.pendingWrites)
        assertEquals("a", repository.findById("a")?.id)
    }

    @Test
    fun `delete returns while the acknowledgement is still pending`() = runTest {
        repository.save(book("a"))
        repository.delete("a")

        assertEquals(2, remote.pendingWrites)
        assertNull(repository.findById("a"))
    }

    @Test
    fun `a rejected write is reported to the failure listener and never thrown`() = runTest {
        val error = IOException("denied")
        repository.save(book("a"))
        repository.delete("b")

        remote.failPendingWrites(error)

        assertEquals(listOf("a" to error, "b" to error), failures)
    }

    @Test
    fun `the later write replaces the whole book`() = runTest {
        repository.save(book("a", title = "First", rating = 4))
        repository.save(book("a", title = "Second", rating = 10))

        assertEquals(book("a", title = "Second", rating = 10), repository.findById("a"))
    }

    @Test
    fun `an edit applied after a delete leaves the book as the edit wrote it`() = runTest {
        repository.save(book("a", title = "Original"))
        repository.delete("a")
        repository.save(book("a", title = "Edited"))

        assertEquals("Edited", repository.findById("a")?.title)
    }
}

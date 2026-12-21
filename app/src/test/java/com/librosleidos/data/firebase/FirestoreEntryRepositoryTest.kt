package com.librosleidos.data.firebase

import app.cash.turbine.test
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.model.TestEntry
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The stored shape of a [TestEntry]: rating as a raw Int, like the Firestore fields. */
data class TestDto(
    val title: String,
    val rating: Int?,
    val epochDay: Long,
    val status: EntryStatus = EntryStatus.FINISHED
)

/**
 * movies-section task 1.3.1 (design D5): [FirestoreEntryRepository] works for
 * any [com.librosleidos.domain.model.LoggedEntry] given its mappers. Specs
 * cloud-book-sync "Client-Side Filter and Sort", "Offline Read and
 * Non-Blocking Write" (shared by movies).
 */
class FirestoreEntryRepositoryTest {

    private val remote = FakeEntriesRemote<TestDto>()
    private val failures = mutableListOf<Pair<String, Throwable>>()
    private val repository = repositoryOn("users/u1/entries")

    private fun repositoryOn(collection: String) = FirestoreEntryRepository<TestEntry, TestDto>(
        remote = remote,
        collection = collection,
        toDto = {
            TestDto(it.title, it.rating?.value, checkNotNull(it.loggedOn).toEpochDay(), it.status)
        },
        toDomain = { dto, id ->
            TestEntry(
                id,
                dto.title,
                dto.rating?.let(::Rating),
                LocalDate.ofEpochDay(dto.epochDay),
                status = dto.status
            )
        },
        onWriteFailed = { id, error -> failures += id to error }
    )

    private fun entry(id: String, rating: Int? = 6, date: LocalDate = LocalDate.of(2024, 1, 1)) =
        TestEntry(id, "Title $id", rating?.let(::Rating), date)

    @Test
    fun `observe filters and sorts through filterAndSort`() = runTest {
        repository.save(entry("a", rating = 4, date = LocalDate.of(2024, 1, 1)))
        repository.save(entry("b", rating = 8, date = LocalDate.of(2024, 3, 1)))
        repository.save(entry("c", rating = 10, date = LocalDate.of(2024, 2, 1)))

        repository.observe(BookSort.DATE_FINISHED_DESC, null, null).test {
            assertEquals(listOf("b", "c", "a"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
        repository.observe(BookSort.RATING_DESC, 7, null).test {
            assertEquals(listOf("c", "b"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
        val bound = LocalDate.of(2024, 2, 1).toEpochDay()
        repository.observe(BookSort.DATE_FINISHED_DESC, null, bound).test {
            assertEquals(listOf("b", "c"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `observe keeps the entries of the requested status, finished by default`() = runTest {
        repository.save(entry("read"))
        repository.save(entry("wanted").copy(status = EntryStatus.WISHLIST))

        repository.observe(BookSort.DATE_FINISHED_DESC, null, null).test {
            assertEquals(listOf("read"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
        repository.observe(BookSort.DATE_FINISHED_DESC, null, null, EntryStatus.WISHLIST).test {
            assertEquals(listOf("wanted"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(EntryStatus.WISHLIST, repository.findById("wanted")?.status)
    }

    @Test
    fun `findById returns the stored entry or null`() = runTest {
        repository.save(entry("a", rating = 9))

        assertEquals(entry("a", rating = 9), repository.findById("a"))
        assertNull(repository.findById("missing"))
    }

    @Test
    fun `save sends the mapped dto to the collection under the entry id`() = runTest {
        repository.save(entry("a", rating = null, date = LocalDate.of(2024, 5, 6)))

        assertEquals(
            TestDto("Title a", null, LocalDate.of(2024, 5, 6).toEpochDay()),
            remote.stored("users/u1/entries", "a")
        )
        assertNull(remote.stored("users/u2/entries", "a"))
    }

    @Test
    fun `delete removes the entry from the collection`() = runTest {
        repository.save(entry("a"))
        repository.delete("a")

        assertNull(remote.stored("users/u1/entries", "a"))
    }

    @Test
    fun `a rejected write reports the entry id and the error`() = runTest {
        val error = IOException("denied")
        repository.save(entry("a"))
        repository.delete("b")

        remote.failPendingWrites(error)

        assertEquals(listOf("a" to error, "b" to error), failures)
    }

    @Test
    fun `a document whose mapping throws IllegalArgumentException is skipped alone`() = runTest {
        val day = LocalDate.of(2024, 1, 1).toEpochDay()
        remote.seed("users/u1/entries", "bad", TestDto("Bad", 11, day))
        remote.seed("users/u1/entries", "good", TestDto("Good", 7, day))

        repository.observe(BookSort.DATE_FINISHED_DESC, null, null).test {
            assertEquals(listOf("good"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(repository.findById("bad"))
    }

    @Test
    fun `a document whose date is outside LocalDate is skipped alone`() = runTest {
        val day = LocalDate.of(2024, 1, 1).toEpochDay()
        remote.seed("users/u1/entries", "far", TestDto("Far", 7, Long.MAX_VALUE))
        remote.seed("users/u1/entries", "good", TestDto("Good", 7, day))

        repository.observe(BookSort.DATE_FINISHED_DESC, null, null).test {
            assertEquals(listOf("good"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
        assertNull(repository.findById("far"))
    }
}

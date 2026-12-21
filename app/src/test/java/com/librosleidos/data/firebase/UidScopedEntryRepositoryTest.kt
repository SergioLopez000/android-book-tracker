package com.librosleidos.data.firebase

import app.cash.turbine.test
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.model.TestEntry
import com.librosleidos.domain.usecase.FakeBookRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * movies-section task 1.3.1 (design D5): [UidScopedEntryRepository] follows
 * the signed-in uid for any [com.librosleidos.domain.model.LoggedEntry], so a
 * user never sees another user's entries. Spec cloud-book-sync "Per-User Book
 * Storage" (shared by movies).
 */
class UidScopedEntryRepositoryTest {

    private val remote = FakeEntriesRemote<TestDto>()
    private val auth = MutableStateFlow<AuthState>(AuthState.SignedOut)
    private val repository = UidScopedEntryRepository<TestEntry>(auth) { uid ->
        FirestoreEntryRepository(
            remote = remote,
            collection = "users/$uid/entries",
            toDto = { TestDto(it.title, it.rating?.value, checkNotNull(it.loggedOn).toEpochDay()) },
            toDomain = { dto, id ->
                TestEntry(
                    id,
                    dto.title,
                    dto.rating?.let(::Rating),
                    LocalDate.ofEpochDay(dto.epochDay)
                )
            },
            onWriteFailed = { _, _ -> }
        )
    }

    private val everything = BookSort.DATE_FINISHED_DESC

    private suspend fun saveAs(uid: String, id: String) {
        auth.value = AuthState.SignedIn(uid)
        repository.save(TestEntry(id, "Title $id", Rating(6), LocalDate.of(2024, 1, 1)))
    }

    @Test
    fun `signed out emits an empty list`() = runTest {
        saveAs("a", "a1")
        auth.value = AuthState.SignedOut

        repository.observe(everything, null, null).test {
            assertEquals(emptyList<TestEntry>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a user switch re-subscribes to the new user's entries`() = runTest {
        saveAs("a", "a1")
        saveAs("b", "b1")
        auth.value = AuthState.SignedIn("a")

        repository.observe(everything, null, null).test {
            assertEquals(listOf("a1"), awaitItem().map { it.id })
            auth.value = AuthState.SignedIn("b")
            assertEquals(listOf("b1"), awaitItem().map { it.id })
            auth.value = AuthState.SignedOut
            assertEquals(emptyList<TestEntry>(), awaitItem())
        }
        assertNull(repository.findById("a1"))
    }

    @Test
    fun `writes go to the signed-in user's collection`() = runTest {
        saveAs("a", "x")
        saveAs("b", "x")

        repository.delete("x")

        assertEquals("Title x", remote.stored("users/a/entries", "x")?.title)
        assertNull(remote.stored("users/b/entries", "x"))
        assertEquals(null, repository.findById("x"))
    }

    @Test
    fun `observe forwards the status, finished by default`() = runTest {
        val inner = FakeBookRepository()
        val scoped = UidScopedEntryRepository(auth) { inner }
        auth.value = AuthState.SignedIn("a")

        scoped.observe(everything, null, null, EntryStatus.WISHLIST).test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(EntryStatus.WISHLIST, inner.lastRequestedStatus)

        scoped.observe(everything, null, null).test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(EntryStatus.FINISHED, inner.lastRequestedStatus)
    }

    @Test
    fun `signed out there is nothing to find and writes fail loudly`() = runTest {
        assertNull(repository.findById("a1"))
        val entry = TestEntry("a1", "Title", null, LocalDate.of(2024, 1, 1))
        assertTrue(
            runCatching {
                repository.save(entry)
            }.exceptionOrNull() is IllegalStateException
        )
        assertTrue(
            runCatching {
                repository.delete("a1")
            }.exceptionOrNull() is IllegalStateException
        )
    }
}

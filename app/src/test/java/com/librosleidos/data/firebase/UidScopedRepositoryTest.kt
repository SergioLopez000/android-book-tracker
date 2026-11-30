package com.librosleidos.data.firebase

import app.cash.turbine.test
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Specs cloud-book-sync "Per-User Book Storage" and "Multi-Device Sync"; design
 * D5: the repository follows the signed-in uid, so a user never sees another
 * user's books. Runs on the JVM against [FakeBooksRemote].
 */
class UidScopedRepositoryTest {

    private val remote = FakeBooksRemote()
    private val auth = MutableStateFlow<AuthState>(AuthState.SignedOut)
    private val repository = UidScopedBookRepository(auth) { uid ->
        FirestoreBookRepository(remote, "users/$uid/books") { _, _ -> }
    }

    private fun book(id: String) =
        Book(id, "Title $id", "Author", null, Rating(3.0f), "", LocalDate.of(2024, 1, 1))

    private val everything = BookSort.DATE_FINISHED_DESC

    private suspend fun saveAs(uid: String, id: String) {
        auth.value = AuthState.SignedIn(uid)
        repository.save(book(id))
    }

    @Test
    fun `signed out emits an empty list`() = runTest {
        saveAs("a", "a1")
        auth.value = AuthState.SignedOut

        repository.observeBooks(everything, 0.5f, null).test {
            assertEquals(emptyList<Book>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a signed in user sees only their own books`() = runTest {
        saveAs("a", "a1")
        saveAs("b", "b1")
        auth.value = AuthState.SignedIn("a")

        repository.observeBooks(everything, 0.5f, null).test {
            assertEquals(listOf("a1"), awaitItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `switching from user A to user B shows none of A's books`() = runTest {
        saveAs("a", "a1")
        saveAs("b", "b1")
        auth.value = AuthState.SignedIn("a")

        repository.observeBooks(everything, 0.5f, null).test {
            assertEquals(listOf("a1"), awaitItem().map { it.id })
            auth.value = AuthState.SignedIn("b")
            assertEquals(listOf("b1"), awaitItem().map { it.id })
            auth.value = AuthState.SignedOut
            assertEquals(emptyList<Book>(), awaitItem())
            auth.value = AuthState.SignedIn("a")
            assertEquals(listOf("a1"), awaitItem().map { it.id })
        }
    }

    @Test
    fun `a write after a user switch lands in the new user's collection`() = runTest {
        saveAs("a", "a1")
        saveAs("b", "b1")

        auth.value = AuthState.SignedIn("a")
        assertEquals(listOf("a1"), remote.idsIn("users/a/books"))
        assertEquals(listOf("b1"), remote.idsIn("users/b/books"))
        assertEquals("a1", repository.findById("a1")?.id)
        assertNull(repository.findById("b1"))
    }

    @Test
    fun `delete removes the book from the current user only`() = runTest {
        saveAs("a", "x")
        saveAs("b", "x")

        repository.delete("x")

        assertEquals(listOf("x"), remote.idsIn("users/a/books"))
        assertEquals(emptyList<String>(), remote.idsIn("users/b/books"))
    }

    @Test
    fun `signed out there is nothing to find and nowhere to write`() = runTest {
        assertNull(repository.findById("a1"))
        assertTrue(
            runCatching {
                repository.save(book("a1"))
            }.exceptionOrNull() is IllegalStateException
        )
        assertTrue(
            runCatching {
                repository.delete("a1")
            }.exceptionOrNull() is IllegalStateException
        )
    }

    @Test
    fun `rapid sign-in, sign-out and sign-in ends on the last user's books only`() = runTest {
        saveAs("a", "a1")
        saveAs("b", "b1")
        auth.value = AuthState.SignedOut

        repository.observeBooks(everything, 0.5f, null).test {
            assertEquals(emptyList<Book>(), awaitItem())
            auth.value = AuthState.SignedIn("a")
            auth.value = AuthState.SignedOut
            auth.value = AuthState.SignedIn("b")
            assertEquals(listOf("b1"), expectMostRecentItem().map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `unsynced writes of the previous user stay in their collection after a user switch`() =
        runTest {
            saveAs("a", "a1")
            assertEquals("a1 is still waiting for the server", 1, remote.pendingWrites)

            saveAs("b", "b1")

            repository.observeBooks(everything, 0.5f, null).test {
                assertEquals(listOf("b1"), awaitItem().map { it.id })
                auth.value = AuthState.SignedIn("a")
                assertEquals(listOf("a1"), awaitItem().map { it.id })
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(listOf("a1"), remote.idsIn("users/a/books"))
            assertEquals(listOf("b1"), remote.idsIn("users/b/books"))
        }
}

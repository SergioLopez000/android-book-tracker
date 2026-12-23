package com.librosleidos.di

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.E2eApp
import com.librosleidos.LibrosLeidosApp
import com.librosleidos.data.firebase.FakeBooksRemote
import com.librosleidos.data.firebase.FakeEntriesRemote
import com.librosleidos.data.firebase.FirestoreBookRepository
import com.librosleidos.data.firebase.FirestoreMovieRepository
import com.librosleidos.data.firebase.MovieDto
import com.librosleidos.data.firebase.UidScopedBookRepository
import com.librosleidos.data.firebase.UidScopedEntryRepository
import com.librosleidos.data.firebase.toFields
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.usecase.SaveBookOutcome
import com.librosleidos.domain.usecase.SaveBookRequest
import com.librosleidos.domain.usecase.SaveMovieOutcome
import com.librosleidos.domain.usecase.SaveMovieRequest
import com.librosleidos.e2e.InMemoryAuthGateway
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * want-to-read follow-up (verify probe of slice 9): a personal save through the real
 * [AppContainer] wiring and the Firestore repositories writes exactly the keys the deployed
 * rules accept. The key lists are read from `firebase/firestore.rules`, so a drift between
 * the app and the rules fails here. Specs cloud-book-sync "Stored Entry Status",
 * "Stored Date Added"; firestore-security-rules "Entry Status Validation".
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = LibrosLeidosApp::class)
class AppContainerWishlistWireTest {

    private val booksRemote = FakeBooksRemote()
    private val moviesRemote = FakeEntriesRemote<MovieDto>()
    private val today = LocalDate.of(2026, 3, 1)
    private val clock =
        Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val container = AppContainer(firestoreBackedServices(), clock)

    @Test
    fun `a wishlist book writes exactly the wishlist rule keys with a server addedAt`() = runTest {
        val outcome = container.saveBookUseCaseFor(listId = null)(
            SaveBookRequest(
                title = "Kindred",
                author = "Octavia E. Butler",
                rating = null,
                dateFinished = null,
                status = EntryStatus.WISHLIST
            )
        )

        assertTrue(outcome is SaveBookOutcome.Saved)
        val fields = storedBookFields()
        assertEquals(ruleKeys("validWishlistBook").hasOnly, fields.keys)
        assertEquals(ruleKeys("validWishlistBook").hasAll, fields.keys)
        assertEquals("wishlist", fields["status"])
        assertEquals(SERVER_TIME, fields["addedAt"])
    }

    @Test
    fun `a finished book writes no status and no addedAt`() = runTest {
        container.saveBookUseCaseFor(listId = null)(
            SaveBookRequest(
                title = "Kindred",
                author = "Octavia E. Butler",
                rating = 4,
                dateFinished = today,
                status = EntryStatus.FINISHED
            )
        )

        val fields = storedBookFields()
        assertFalse(fields.containsKey("status"))
        assertFalse(fields.containsKey("addedAt"))
    }

    @Test
    fun `a wishlist movie with year and poster writes exactly the allowed wishlist keys`() =
        runTest {
            val outcome = container.saveMovieUseCaseFor(listId = null)(
                SaveMovieRequest(
                    title = "Perfect Days",
                    director = "Wim Wenders",
                    year = 2023,
                    posterUrl = "https://image.tmdb.org/t/p/w342/p.jpg",
                    dateWatched = null,
                    status = EntryStatus.WISHLIST
                )
            )

            assertTrue(outcome is SaveMovieOutcome.Saved)
            val fields = storedMovieFields()
            assertEquals(ruleKeys("validWishlistMovie").hasOnly, fields.keys)
            assertEquals("wishlist", fields["status"])
            assertEquals(SERVER_TIME, fields["addedAt"])
        }

    @Test
    fun `a minimal wishlist movie writes the required keys and nothing outside the rule`() =
        runTest {
            container.saveMovieUseCaseFor(listId = null)(
                SaveMovieRequest(
                    title = "Perfect Days",
                    dateWatched = null,
                    status = EntryStatus.WISHLIST
                )
            )

            val keys = storedMovieFields().keys
            val rule = ruleKeys("validWishlistMovie")
            assertTrue("missing ${rule.hasAll - keys}", keys.containsAll(rule.hasAll))
            assertTrue("not allowed ${keys - rule.hasOnly}", rule.hasOnly.containsAll(keys))
        }

    @Test
    fun `a finished movie writes no status and no addedAt`() = runTest {
        container.saveMovieUseCaseFor(listId = null)(
            SaveMovieRequest(title = "Perfect Days", dateWatched = today)
        )

        val fields = storedMovieFields()
        assertFalse(fields.containsKey("status"))
        assertFalse(fields.containsKey("addedAt"))
    }

    private suspend fun storedBookFields(): Map<String, Any?> {
        val id = booksRemote.observe(BOOKS).first().single().id
        return checkNotNull(booksRemote.storedFields(BOOKS, id))
    }

    private suspend fun storedMovieFields(): Map<String, Any?> {
        val entry = moviesRemote.observe(MOVIES).first().single()
        return entry.dto.toFields(updatedAt = SERVER_TIME)
    }

    private fun firestoreBackedServices(): CloudServices {
        val inMemory = E2eApp().cloudServices()
        val auth = InMemoryAuthGateway(initial = AuthState.SignedIn(UID))
        return CloudServices(
            auth = auth,
            bookRepository = UidScopedBookRepository(auth.authState) { uid ->
                FirestoreBookRepository(booksRemote, "users/$uid/books")
            },
            movieRepository = UidScopedEntryRepository(auth.authState) { uid ->
                FirestoreMovieRepository(moviesRemote, "users/$uid/movies")
            },
            sharedLists = inMemory.sharedLists,
            listBooks = inMemory.listBooks,
            listMovies = inMemory.listMovies,
            invites = inMemory.invites,
            accountDeletion = inMemory.accountDeletion,
            localCache = inMemory.localCache,
            metadataFallback = inMemory.metadataFallback,
            movieMetadata = inMemory.movieMetadata
        )
    }

    private data class RuleKeys(val hasOnly: Set<String>, val hasAll: Set<String>)

    /** The `hasOnly` and `hasAll` key lists of a rules function in `firebase/firestore.rules`. */
    private fun ruleKeys(function: String): RuleKeys {
        val rules = File("../firebase/firestore.rules").readText()
        val match = checkNotNull(
            Regex(
                """function $function\(\)[\s\S]*?hasOnly\(\[(.*?)]\)[\s\S]*?hasAll\(\[(.*?)]\)"""
            ).find(rules)
        ) { "$function not found in firestore.rules" }
        fun keys(list: String) = list.split(',').map { it.trim().removeSurrounding("'") }.toSet()
        return RuleKeys(keys(match.groupValues[1]), keys(match.groupValues[2]))
    }

    private companion object {
        const val UID = "wire-user"
        const val BOOKS = "users/$UID/books"
        const val MOVIES = "users/$UID/movies"
        const val SERVER_TIME = "server-time"
    }
}

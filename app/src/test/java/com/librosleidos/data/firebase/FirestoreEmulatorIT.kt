package com.librosleidos.data.firebase

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Source
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Integration tests of the Firestore adapter against the Firebase emulators
 * (specs cloud-book-sync "Per-User Book Storage", "Multi-Device Sync", "Offline
 * Read and Non-Blocking Write", "Per-User Movie Storage", "Stored Movie Fields";
 * firestore-security-rules "Personal Book Access", "Personal Movie Access").
 * The emulator loads `firebase/firestore.rules`, so a write the rules reject
 * shows up as a missing document.
 *
 * Skipped unless both emulator hosts are set, which `firebase emulators:exec
 * --only firestore,auth` does, so the default `:app:testDebugUnitTest` stays
 * emulator-free. Run it with `scripts/run-firestore-adapter-it.sh`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FirestoreEmulatorIT {
    private val firestoreHost: String? = System.getenv("FIRESTORE_EMULATOR_HOST")
    private val authHost: String? = System.getenv("FIREBASE_AUTH_EMULATOR_HOST")

    private lateinit var auth: FirebaseAuth
    private lateinit var app: FirebaseApp
    private lateinit var db: FirebaseFirestore
    private val authState = MutableStateFlow<AuthState>(AuthState.SignedOut)
    private val remote by lazy { FirestoreBooksRemote { db } }
    private val repository by lazy {
        UidScopedBookRepository(authState) { uid ->
            FirestoreBookRepository(remote, "users/$uid/books")
        }
    }

    @Before
    fun connectToTheEmulators() {
        assumeTrue(
            "needs the Firestore and Auth emulators",
            firestoreHost != null && authHost != null
        )
        val context: Context = ApplicationProvider.getApplicationContext()
        val options = (FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()).options
        // A named app per test: settings and emulator hosts are fixed once an instance is used.
        app = FirebaseApp.initializeApp(context, options, UUID.randomUUID().toString())
        auth =
            FirebaseAuth.getInstance(app).apply {
                useEmulator(authHost!!.substringBefore(":"), authHost.substringAfter(":").toInt())
            }
        db = openFirestore(persistent = false)
    }

    private fun openFirestore(persistent: Boolean) = FirebaseFirestore.getInstance(app).apply {
        useEmulator(
            firestoreHost!!.substringBefore(":"),
            firestoreHost.substringAfter(":").toInt()
        )
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(
                if (persistent) {
                    PersistentCacheSettings.newBuilder().build()
                } else {
                    MemoryCacheSettings.newBuilder().build()
                }
            )
            .build()
    }

    /**
     * The SDKs complete callbacks on the main looper, which Robolectric pauses, so
     * the test thread drains it while the coroutine runs on another thread.
     */
    private fun <T> await(block: suspend () -> T): T {
        val result = CoroutineScope(Dispatchers.Default).async { block() }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS)
        while (!result.isCompleted) {
            check(System.nanoTime() < deadline) { "Timed out waiting for the emulator" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(POLL_MILLIS)
        }
        shadowOf(Looper.getMainLooper()).idle()
        @Suppress("OPT_IN_USAGE")
        return result.getCompleted()
    }

    private fun signUp(): String {
        val user = await {
            auth.createUserWithEmailAndPassword(
                "${UUID.randomUUID()}@example.com",
                "secret-123"
            ).await()
        }.user
        authState.value = AuthState.SignedIn(user!!.uid)
        return user.uid
    }

    private fun book(title: String) = Book(
        id = UUID.randomUUID().toString(),
        title = title,
        author = "Author",
        coverUrl = null,
        rating = Rating(9),
        review = "Review",
        dateFinished = LocalDate.of(2024, 3, 15)
    )

    private fun observed() = await {
        repository.observe(BookSort.DATE_FINISHED_DESC, null, null).first()
    }

    private fun existsOnServer(uid: String, id: String) =
        await { db.document("users/$uid/books/$id").get(Source.SERVER).await() }

    private fun flush() = await { db.waitForPendingWrites().await() }

    @Test
    fun aSavedBookIsAcceptedByTheRulesAndStoredWithAServerTimestamp() {
        val uid = signUp()
        val dune = book("Dune")

        await { repository.save(dune) }
        flush()

        val stored = existsOnServer(uid, dune.id)
        assertTrue("the rules rejected the write", stored.exists())
        assertEquals("Dune", stored.getString("title"))
        assertNotNull(stored.getTimestamp("updatedAt"))
        assertEquals(listOf(dune), observed())
    }

    @Test
    fun aRatedBookIsStoredAsAnIntegerAndClearingItRemovesTheField() {
        val uid = signUp()
        val rated = book("Rated").copy(rating = Rating(7))

        await { repository.save(rated) }
        flush()
        val stored = existsOnServer(uid, rated.id)
        assertTrue("the rules rejected the rated write", stored.exists())
        assertEquals(7L, stored.get("rating"))

        val cleared = rated.copy(rating = null)
        await { repository.save(cleared) }
        flush()
        val after = existsOnServer(uid, rated.id)
        assertTrue("the rules rejected the unrated write", after.exists())
        assertFalse("an unrated book has no rating field", after.contains("rating"))
        assertEquals(listOf(cleared), observed())
    }

    @Test
    fun aUserNeverSeesAnotherUsersBooks() {
        val uidA = signUp()
        val ofA = book("Only A")
        await { repository.save(ofA) }
        flush()
        assertTrue(existsOnServer(uidA, ofA.id).exists())

        signUp()
        assertEquals(emptyList<Book>(), observed())
        val ofB = book("Only B")
        await { repository.save(ofB) }
        flush()
        assertEquals(listOf(ofB), observed())

        val readingAsOther = FirestoreBookRepository(remote, "users/$uidA/books")
        val emissions =
            await { readingAsOther.observe(BookSort.DATE_FINISHED_DESC, null, null).toList() }
        assertEquals(
            "the rules must deny reading another user's collection",
            emptyList<List<Book>>(),
            emissions
        )
    }

    @Test
    fun anOfflineWriteIsVisibleFromTheCacheAndUploadedOnReconnect() {
        val uid = signUp()
        val emma = book("Emma")
        await { db.disableNetwork().await() }

        await { repository.save(emma) }

        assertEquals(listOf(emma), observed())
        await { db.enableNetwork().await() }
        flush()
        assertTrue(existsOnServer(uid, emma.id).exists())
        assertFalse(observed().isEmpty())
    }

    @Test
    fun signOutClearsTheLocalCacheSoTheNextUserCannotReadIt() {
        db = openFirestore(persistent = true)
        val uid = signUp()
        val dune = book("Dune")
        await { repository.save(dune) }
        flush()
        assertTrue("the book is cached", cachedBook(db, uid, dune.id))
        val cache = FirestoreLocalCache(PersistentFirestore { db })

        await {
            cache.awaitPendingWrites()
            cache.terminate()
            cache.clearPersistence()
        }

        assertFalse(
            "the cache was cleared",
            cachedBook(openFirestore(persistent = true), uid, dune.id)
        )
    }

    private val movies by lazy {
        UidScopedEntryRepository(authState) { uid ->
            val moviesRemote = FirestoreMoviesRemote(PersistentFirestore { db })
            FirestoreMovieRepository(moviesRemote, "users/$uid/movies")
        }
    }

    private fun movie(title: String) = Movie(
        id = UUID.randomUUID().toString(),
        title = title,
        director = "Celine Song",
        year = 2023,
        rating = Rating(8),
        review = "Review",
        dateWatched = LocalDate.of(2025, 2, 22)
    )

    private fun observedMovies() = await {
        movies.observe(BookSort.DATE_FINISHED_DESC, null, null).first()
    }

    private fun movieOnServer(uid: String, id: String) =
        await { db.document("users/$uid/movies/$id").get(Source.SERVER).await() }

    @Test
    fun aSavedMovieIsAcceptedByTheRulesAndStoredApartFromTheBooks() {
        val uid = signUp()
        val pastLives = movie("Past Lives")

        await { movies.save(pastLives) }
        flush()

        val stored = movieOnServer(uid, pastLives.id)
        assertTrue("the rules rejected the movie write", stored.exists())
        assertEquals(2023L, stored.get("year"))
        assertEquals(8L, stored.get("rating"))
        assertNotNull(stored.getTimestamp("updatedAt"))
        assertFalse(existsOnServer(uid, pastLives.id).exists())
        assertEquals(listOf(pastLives), observedMovies())
        assertEquals(emptyList<Book>(), observed())
    }

    @Test
    fun clearingAMovieRatingAndYearRemovesBothFields() {
        val uid = signUp()
        val rated = movie("Rated")
        await { movies.save(rated) }
        flush()

        val cleared = rated.copy(rating = null, year = null, director = "")
        await { movies.save(cleared) }
        flush()

        val after = movieOnServer(uid, rated.id)
        assertTrue("the rules rejected the cleared write", after.exists())
        assertFalse(after.contains("rating"))
        assertFalse(after.contains("year"))
        assertEquals(listOf(cleared), observedMovies())
    }

    @Test
    fun anOfflineMovieSaveReturnsIsReadFromTheCacheAndUploadsOnReconnect() {
        val uid = signUp()
        val dune = movie("Dune")
        await { db.disableNetwork().await() }

        await { movies.save(dune) }

        assertEquals(listOf(dune), observedMovies())
        await { db.enableNetwork().await() }
        flush()
        assertTrue(movieOnServer(uid, dune.id).exists())
    }

    private fun cachedBook(firestore: FirebaseFirestore, uid: String, id: String): Boolean =
        runCatching {
            await { firestore.document("users/$uid/books/$id").get(Source.CACHE).await() }
        }.getOrNull()?.exists() == true

    private companion object {
        const val TIMEOUT_SECONDS = 30L
        const val POLL_MILLIS = 10L
    }
}

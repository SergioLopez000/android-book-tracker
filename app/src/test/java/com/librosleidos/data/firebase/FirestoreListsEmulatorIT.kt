package com.librosleidos.data.firebase

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Source
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.model.SharedList
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Integration test of the list adapter and the cascade against the Firebase emulators and the real
 * `firebase/firestore.rules` (specs shared-book-lists "Create List", "Delete List"; firestore-security-rules
 * "List Access by Membership"). Skipped without the emulator hosts, like [FirestoreEmulatorIT], so the
 * default unit run stays emulator-free. Run it with `scripts/run-firestore-adapter-it.sh`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class FirestoreListsEmulatorIT {
    private val firestoreHost: String? = System.getenv("FIRESTORE_EMULATOR_HOST")
    private val authHost: String? = System.getenv("FIREBASE_AUTH_EMULATOR_HOST")

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    @Before
    fun connectToTheEmulators() {
        assumeTrue(
            "needs the Firestore and Auth emulators",
            firestoreHost != null && authHost != null
        )
        val context: Context = ApplicationProvider.getApplicationContext()
        val options = (FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()).options
        val app = FirebaseApp.initializeApp(context, options, UUID.randomUUID().toString())
        auth = FirebaseAuth.getInstance(app).apply {
            useEmulator(authHost!!.substringBefore(":"), authHost.substringAfter(":").toInt())
        }
        db = FirebaseFirestore.getInstance(app).apply {
            useEmulator(
                firestoreHost!!.substringBefore(":"),
                firestoreHost.substringAfter(":").toInt()
            )
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
    }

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

    private fun signUp(): String = await {
        auth.createUserWithEmailAndPassword(
            "${UUID.randomUUID()}@example.com",
            "secret-123"
        ).await()
    }.user!!.uid

    private fun book(title: String) = Book(
        UUID.randomUUID().toString(),
        title,
        "Author",
        null,
        Rating(8),
        "",
        LocalDate.of(2024, 3, 15)
    )

    private fun exists(path: String) = await {
        db.document(path).get(Source.SERVER).await()
    }.exists()

    // After the cascade the caller is no longer a member, so the rules (rightly) deny its reads. The
    // emulator's `owner` token bypasses the rules, which makes it the only way to check the documents are gone.
    private fun existsAsAdmin(path: String): Boolean {
        val projectId = db.app.options.projectId
        val url =
            URL("http://$firestoreHost/v1/projects/$projectId/databases/(default)/documents/$path")
        val connection = url.openConnection() as HttpURLConnection
        connection.setRequestProperty("Authorization", "Bearer owner")
        return try {
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> true
                HttpURLConnection.HTTP_NOT_FOUND -> false
                else -> error("Unexpected emulator response $code for $path")
            }
        } finally {
            connection.disconnect()
        }
    }

    @Test
    fun aCreatedListIsObservedAndItsBooksAreSharedAndCascadeDeleted() {
        val uid = signUp()
        val remote = FirestoreListsRemote { db }
        val repository = FirestoreSharedListRepository(remote, FirestoreBooksRemote { db }, uid)
        val list = SharedList(UUID.randomUUID().toString(), "Club")

        await { repository.createList(list, Member(uid, "Me")) }
        val dune = book("Dune")
        await { repository.bookRepositoryFor(list.id).save(dune) }
        await { db.waitForPendingWrites().await() }

        assertEquals(listOf(list), await { repository.observeLists().first { it.isNotEmpty() } })
        assertTrue("the rules rejected the list book", exists("lists/${list.id}/books/${dune.id}"))

        await { repository.deleteList(list.id) }

        assertFalse(existsAsAdmin("lists/${list.id}"))
        assertFalse(existsAsAdmin("lists/${list.id}/books/${dune.id}"))
        assertFalse(existsAsAdmin("lists/${list.id}/members/$uid"))
    }

    @Test
    fun aMovieListHoldsMovieCopiesDeniesBookCopiesAndCascadesTheMovies() {
        val uid = signUp()
        val repository = FirestoreSharedListRepository(
            FirestoreListsRemote { db },
            FirestoreBooksRemote { db },
            uid,
            FirestoreMoviesRemote(PersistentFirestore { db })
        )
        val list = SharedList(UUID.randomUUID().toString(), "Films", ListKind.MOVIES)
        val movie = Movie(
            UUID.randomUUID().toString(),
            "Past Lives",
            "Celine Song",
            2023,
            Rating(8),
            "",
            LocalDate.of(2025, 2, 22)
        )

        await { repository.createList(list, Member(uid, "Me")) }
        await { repository.movieRepositoryFor(list.id).save(movie) }
        await { db.waitForPendingWrites().await() }

        assertEquals(listOf(list), await { repository.observeLists().first { it.isNotEmpty() } })
        assertTrue("the rules rejected the movie", exists("lists/${list.id}/movies/${movie.id}"))
        val bookCopy = runCatching {
            await {
                db.document("lists/${list.id}/books/b1")
                    .set(BookCodec.encode(book("Dune").toDto(), FieldValue.serverTimestamp()))
                    .await()
            }
        }.exceptionOrNull()
        assertTrue("the rules must deny a book in a movie list", bookCopy != null)

        await { repository.deleteList(list.id) }

        assertFalse(existsAsAdmin("lists/${list.id}"))
        assertFalse(existsAsAdmin("lists/${list.id}/movies/${movie.id}"))
        assertFalse(existsAsAdmin("lists/${list.id}/members/$uid"))
    }

    @Test
    fun aNonMemberCannotDeleteAnotherUsersList() {
        val owner = signUp()
        val ownerRepository =
            FirestoreSharedListRepository(
                FirestoreListsRemote {
                    db
                },
                FirestoreBooksRemote { db },
                owner
            )
        val list = SharedList(UUID.randomUUID().toString(), "Private")
        await { ownerRepository.createList(list, Member(owner, "Owner")) }

        val intruder = signUp()
        val intruderRepository =
            FirestoreSharedListRepository(
                FirestoreListsRemote {
                    db
                },
                FirestoreBooksRemote { db },
                intruder
            )
        val failure = runCatching {
            await { intruderRepository.deleteList(list.id) }
        }.exceptionOrNull()

        assertTrue("the rules must deny a non-member", failure != null)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 30L
        const val POLL_MILLIS = 10L
    }
}

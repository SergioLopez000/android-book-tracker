package com.librosleidos.di

import android.content.Context
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.FirebaseApp
import com.librosleidos.E2eApp
import com.librosleidos.LibrosLeidosApp
import com.librosleidos.data.firebase.FirestoreLocalCache
import com.librosleidos.data.firebase.UidScopedBookRepository
import com.librosleidos.data.firebase.UidScopedEntryRepository
import com.librosleidos.data.firebase.UidScopedSharedListRepository
import com.librosleidos.data.remote.CallableMetadataSource
import com.librosleidos.data.remote.CallableMovieMetadataSource
import com.librosleidos.data.remote.OpenLibraryMetadataSource
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.port.BookMetadataSource
import com.librosleidos.domain.port.EntryRepository
import com.librosleidos.domain.usecase.SaveBookOutcome
import com.librosleidos.domain.usecase.SaveBookRejection
import com.librosleidos.domain.usecase.SaveBookRequest
import com.librosleidos.domain.usecase.SaveMovieOutcome
import com.librosleidos.domain.usecase.SaveMovieRejection
import com.librosleidos.domain.usecase.SaveMovieRequest
import com.librosleidos.e2e.InMemoryBookRepository
import com.librosleidos.e2e.InMemoryEntryRepository
import com.librosleidos.e2e.InMemorySharedListRepository
import com.librosleidos.ui.edit.BookEditUiState
import com.librosleidos.ui.edit.BookEditViewModel
import com.librosleidos.ui.movieedit.MovieEditField
import com.librosleidos.ui.movieedit.MovieEditUiState
import com.librosleidos.ui.movieedit.MovieEditViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Specs cloud-book-sync "Storage Behind a Port" and e2e-testing "Test-Only
 * In-Memory Wiring"; design D9: the production application wires the Firestore
 * repository, while the e2e application keeps the in-memory one.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = LibrosLeidosApp::class)
class AppContainerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val pastLives = Movie(
        id = "m1",
        title = "Past Lives",
        director = "Celine Song",
        year = 2023,
        rating = null,
        review = "",
        dateWatched = LocalDate.of(2025, 2, 22)
    )

    @Before
    fun initFirebase() {
        // On a device FirebaseInitProvider does this before Application.onCreate.
        FirebaseApp.initializeApp(context)
    }

    @Test
    fun `the default container stores books in Firestore, scoped to the signed in user`() {
        val app = context as LibrosLeidosApp

        val container = AppContainer(app.cloudServices())

        assertTrue(container.bookRepository is UidScopedBookRepository)
    }

    @Test
    fun `the default services clear the Firestore cache on sign-out`() {
        val app = context as LibrosLeidosApp

        assertTrue(app.cloudServices().localCache is FirestoreLocalCache)
    }

    @Test
    fun `the e2e services still wire the in-memory repository`() {
        val container = AppContainer(E2eApp().cloudServices())

        assertTrue(container.bookRepository is InMemoryBookRepository)
    }

    private suspend fun <T : LoggedEntry> EntryRepository<T>.all(
        status: EntryStatus = EntryStatus.FINISHED
    ) = observe(BookSort.DATE_FINISHED_DESC, null, null, status).first()

    private val kindredRequest = SaveBookRequest(
        title = "Kindred",
        author = "Octavia E. Butler",
        rating = null,
        dateFinished = null,
        status = EntryStatus.WISHLIST
    )
    private val pastLivesRequest =
        SaveMovieRequest(title = "Past Lives", dateWatched = null, status = EntryStatus.WISHLIST)

    /** want-to-read task 3.4 (design D15, S10): the list edit forms save finished entries only. */
    @Test
    fun `the list edit save use cases reject the wishlist and store nothing in the list`() =
        runTest {
            val services = E2eApp().cloudServices()
            val container = AppContainer(services)

            assertEquals(
                SaveBookOutcome.Rejected(SaveBookRejection.WISHLIST_NOT_ALLOWED),
                container.saveBookUseCaseFor(listId = "l1")(kindredRequest)
            )
            assertEquals(
                SaveMovieOutcome.Rejected(SaveMovieRejection.WISHLIST_NOT_ALLOWED),
                container.saveMovieUseCaseFor(listId = "l1")(pastLivesRequest)
            )
            for (status in EntryStatus.entries) {
                assertEquals(emptyList<Book>(), services.listBooks("l1").all(status))
                assertEquals(emptyList<Movie>(), services.listMovies("l1").all(status))
                assertEquals(emptyList<Book>(), container.bookRepository.all(status))
                assertEquals(emptyList<Movie>(), container.movieRepository.all(status))
            }
        }

    @Test
    fun `the personal edit save use cases accept the wishlist`() = runTest {
        val container = AppContainer(E2eApp().cloudServices())

        val book = container.saveBookUseCaseFor(listId = null)(kindredRequest)
        val movie = container.saveMovieUseCaseFor(listId = null)(pastLivesRequest)

        assertTrue(book is SaveBookOutcome.Saved)
        assertTrue(movie is SaveMovieOutcome.Saved)
        assertEquals(
            listOf("Kindred"),
            container.bookRepository.all(EntryStatus.WISHLIST).map { it.title }
        )
        assertEquals(
            listOf("Past Lives"),
            container.movieRepository.all(EntryStatus.WISHLIST).map { it.title }
        )
    }

    @Test
    fun `the default container stores movies in Firestore, scoped to the signed in user`() {
        val app = context as LibrosLeidosApp

        val container = AppContainer(app.cloudServices())

        assertTrue(container.movieRepository is UidScopedEntryRepository<*>)
    }

    @Test
    fun `the e2e services keep movies in memory, apart from books, and clear both`() = runTest {
        val services = E2eApp().cloudServices()
        val container = AppContainer(services)
        val movies = container.movieRepository
        assertTrue(movies is InMemoryEntryRepository<*>)
        assertEquals(emptyList<Movie>(), movies.all())

        movies.save(pastLives)
        assertEquals(pastLives, movies.findById("m1"))
        assertEquals(emptyList<Book>(), container.bookRepository.all())

        services.localCache.clearPersistence()
        assertNull(movies.findById("m1"))
    }

    @Test
    fun `the movie edit factory shares one clock between the view model and the save use case`() =
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            val today = LocalDate.of(2025, 3, 1)
            val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
            val container = AppContainer(E2eApp().cloudServices(), clock)
            val viewModel = container.movieEditViewModelFactory(movieId = null)
                .create(MovieEditViewModel::class.java, CreationExtras.Empty)

            assertEquals(today, viewModel.uiState.value.dateWatched)
            viewModel.onTitleChanged("Past Lives")
            viewModel.onDateWatchedChanged(today.plusDays(1))
            viewModel.onSaveRequested()

            assertEquals(
                setOf(MovieEditField.DATE_WATCHED),
                viewModel.uiState.value.fieldErrors.keys
            )
            assertEquals(emptyList<Movie>(), container.movieRepository.all())
        }

    /** want-to-read slice 3 review R2-001: the book save use cases use the container clock, like the movie ones. */
    @Test
    fun `the book save use cases judge a future date by the container clock`() = runTest {
        val today = LocalDate.of(2025, 3, 1)
        val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
        val services = E2eApp().cloudServices()
        val container = AppContainer(services, clock)
        val tomorrow = SaveBookRequest(
            title = "Kindred",
            author = "Octavia E. Butler",
            rating = null,
            dateFinished = today.plusDays(1)
        )

        for (listId in listOf(null, "l1")) {
            assertEquals(
                "list $listId",
                SaveBookOutcome.Rejected(SaveBookRejection.FUTURE_DATE_FINISHED),
                container.saveBookUseCaseFor(listId)(tomorrow)
            )
        }
        assertEquals(emptyList<Book>(), container.bookRepository.all())
        assertEquals(emptyList<Book>(), services.listBooks("l1").all())
    }

    /**
     * want-to-read task 9.3 (design D12, D15): only the personal forms offer the status; `wishlist`
     * starts a new entry as want to read/watch and `finish` opens a wishlist entry as finished with
     * today from the container clock. A list form ignores both.
     */
    @Test
    fun `the edit factories offer the status on personal forms only, with wishlist and finish`() =
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            val today = LocalDate.of(2025, 3, 1)
            val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
            val container = AppContainer(E2eApp().cloudServices(), clock)
            val added = Instant.parse("2025-02-01T10:00:00Z")
            container.bookRepository.save(
                Book("k", "Kindred", "", null, null, "", null, EntryStatus.WISHLIST, added)
            )
            container.movieRepository.save(
                pastLives.copy(dateWatched = null, status = EntryStatus.WISHLIST, addedAt = added)
            )
            fun book(id: String?, listId: String?, wishlist: Boolean, finish: Boolean) =
                container.bookEditViewModelFactory(id, listId, wishlist, finish)
                    .create(BookEditViewModel::class.java, CreationExtras.Empty).uiState.value
            fun movie(id: String?, listId: String?, wishlist: Boolean, finish: Boolean) =
                container.movieEditViewModelFactory(id, listId, wishlist, finish)
                    .create(MovieEditViewModel::class.java, CreationExtras.Empty).uiState.value

            val wantedBook = book(null, null, wishlist = true, finish = false)
            val listBook = book(null, "l1", wishlist = true, finish = false)
            val markedBook = book("k", null, wishlist = false, finish = true)
            val wantedMovie = movie(null, null, wishlist = true, finish = false)
            val listMovie = movie(null, "l1", wishlist = true, finish = false)
            val markedMovie = movie("m1", null, wishlist = false, finish = true)

            assertEquals(Triple(true, EntryStatus.WISHLIST, null), wantedBook.statusTriple())
            assertEquals(Triple(false, EntryStatus.FINISHED, today), listBook.statusTriple())
            assertEquals(Triple(true, EntryStatus.FINISHED, today), markedBook.statusTriple())
            assertEquals(Triple(true, EntryStatus.WISHLIST, null), wantedMovie.statusTriple())
            assertEquals(Triple(false, EntryStatus.FINISHED, today), listMovie.statusTriple())
            assertEquals(Triple(true, EntryStatus.FINISHED, today), markedMovie.statusTriple())
        }

    private fun BookEditUiState.statusTriple() = Triple(statusEditable, status, dateFinished)

    private fun MovieEditUiState.statusTriple() = Triple(statusEditable, status, dateWatched)

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the default services scope shared lists to the signed in user`() {
        val app = context as LibrosLeidosApp

        assertTrue(app.cloudServices().sharedLists is UidScopedSharedListRepository)
    }

    @Test
    fun `the e2e services wire the in-memory shared lists`() {
        val services = E2eApp().cloudServices()

        assertTrue(services.sharedLists is InMemorySharedListRepository)
    }

    @Test
    fun `the default container chains Open Library primary with the callable metadata fallback`() {
        val app = context as LibrosLeidosApp
        val services = app.cloudServices()
        val container = AppContainer(services)

        val fallback: BookMetadataSource = services.metadataFallback
        assertTrue(fallback is CallableMetadataSource)
        assertTrue(container.metadataSource.primary is OpenLibraryMetadataSource)
        assertSame(fallback, container.metadataSource.fallback)
    }

    @Test
    fun `the default cloud services expose the callable movie metadata source`() {
        val services = (context as LibrosLeidosApp).cloudServices()

        assertTrue(services.movieMetadata is CallableMovieMetadataSource)
        assertNotNull(AppContainer(services).searchMovieMetadataUseCase)
    }
}

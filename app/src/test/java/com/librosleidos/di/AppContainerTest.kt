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
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.port.BookMetadataSource
import com.librosleidos.domain.port.EntryRepository
import com.librosleidos.e2e.InMemoryBookRepository
import com.librosleidos.e2e.InMemoryEntryRepository
import com.librosleidos.e2e.InMemorySharedListRepository
import com.librosleidos.ui.movieedit.MovieEditField
import com.librosleidos.ui.movieedit.MovieEditViewModel
import java.time.Clock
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

    private suspend fun <T : LoggedEntry> EntryRepository<T>.all() =
        observe(BookSort.DATE_FINISHED_DESC, null, null).first()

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

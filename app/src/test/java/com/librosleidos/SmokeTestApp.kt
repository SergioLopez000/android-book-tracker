package com.librosleidos

import com.librosleidos.di.CloudServices
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.Movie
import com.librosleidos.e2e.InMemoryAccountDeletion
import com.librosleidos.e2e.InMemoryAuthGateway
import com.librosleidos.e2e.InMemoryBookMetadataSource
import com.librosleidos.e2e.InMemoryBookRepository
import com.librosleidos.e2e.InMemoryEntryRepository
import com.librosleidos.e2e.InMemoryInviteRepository
import com.librosleidos.e2e.InMemoryLocalCache
import com.librosleidos.e2e.InMemoryMovieMetadataSource
import com.librosleidos.e2e.InMemorySharedListRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Application for Robolectric tests that launch [MainActivity] (design D9),
 * selected with `@Config(application = SmokeTestApp::class)`. Auth is a
 * controllable in-memory gateway that starts signed in; the book and movie
 * stores and the local cache are in memory, so the smoke test proves the graph assembles.
 */
class SmokeTestApp : LibrosLeidosApp() {

    val authGateway = InMemoryAuthGateway(initial = AuthState.SignedIn("smoke-user"))

    val books = InMemoryBookRepository()

    /** The personal movie store and the shared lists, exposed so a smoke test can inspect where a save landed. */
    val movies = InMemoryEntryRepository<Movie>()
    val lists = InMemorySharedListRepository()

    /**
     * Frozen when the app is created, so a smoke test that reads today from it sees the same
     * date the edit screens prefill, even when the test runs across midnight.
     */
    val fixedClock: Clock = Clock.fixed(Instant.now(), ZoneId.systemDefault())

    override fun clock(): Clock = fixedClock

    override fun cloudServices(): CloudServices = CloudServices(
        auth = authGateway,
        bookRepository = books,
        movieRepository = movies,
        sharedLists = lists,
        listBooks = lists::booksOf,
        listMovies = lists::moviesOf,
        invites = InMemoryInviteRepository(lists),
        accountDeletion = { InMemoryAccountDeletion(authGateway) },
        localCache = InMemoryLocalCache(books, movies),
        metadataFallback = InMemoryBookMetadataSource(),
        movieMetadata = InMemoryMovieMetadataSource()
    )
}

package com.librosleidos.ui.movieedit

import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.domain.port.MovieMetadataSource
import com.librosleidos.domain.usecase.FakeMovieRepository
import com.librosleidos.domain.usecase.GetEntryByIdUseCase
import com.librosleidos.domain.usecase.SaveMovieUseCase
import com.librosleidos.domain.usecase.SearchMovieMetadataUseCase
import com.librosleidos.ui.MainDispatcherRule
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Spec movie-entry "Movie Metadata Lookup" (view model side), metadata-proxy slice 11. */
@OptIn(ExperimentalCoroutinesApi::class)
class MovieEditViewModelLookupTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 6, 15)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val poster = "https://image.tmdb.org/t/p/w185/a.jpg"
    private val repository = FakeMovieRepository()

    private class Source(var handler: suspend (String) -> Result<List<MovieMetadata>>) :
        MovieMetadataSource {
        val queries = mutableListOf<String>()
        override suspend fun search(query: String): Result<List<MovieMetadata>> {
            queries += query
            return handler(query)
        }
    }

    private fun vm(source: Source, movieId: String? = null, lookup: Boolean = true) =
        MovieEditViewModel(
            saveMovie = SaveMovieUseCase(repository, clock = clock),
            getMovieById = GetEntryByIdUseCase(repository),
            clock = clock,
            movieId = movieId,
            searchMetadata = if (lookup) SearchMovieMetadataUseCase(source) else null
        )

    private fun ok(vararg items: MovieMetadata) = Source { Result.success(items.toList()) }

    @Test
    fun `lookup is enabled and Idle on add, absent on edit and without a use case`() {
        assertTrue(vm(ok()).uiState.value.searchEnabled)
        assertEquals(MovieSearchState.Idle, vm(ok()).uiState.value.search)
        assertFalse(vm(ok(), movieId = "m1").uiState.value.searchEnabled)
        assertFalse(vm(ok(), lookup = false).uiState.value.searchEnabled)
    }

    @Test
    fun `search goes Loading then Results and the query is kept`() = runTest {
        val gate = CompletableDeferred<Result<List<MovieMetadata>>>()
        val model = vm(Source { gate.await() })
        model.onSearchQueryChanged("alien")
        model.onSearchRequested()
        assertEquals("alien", model.uiState.value.searchQuery)
        assertEquals(MovieSearchState.Loading, model.uiState.value.search)
        val alien = MovieMetadata("Alien", 1979, poster)
        gate.complete(Result.success(listOf(alien)))
        advanceUntilIdle()
        assertEquals(MovieSearchState.Results(listOf(alien)), model.uiState.value.search)
    }

    @Test
    fun `empty results are Results empty and failure is Unavailable with fields untouched`() =
        runTest {
            val source = ok()
            val model = vm(source)
            model.onTitleChanged("Mine")
            model.onSearchQueryChanged("zzzz")
            model.onSearchRequested()
            advanceUntilIdle()
            assertEquals(MovieSearchState.Results(emptyList()), model.uiState.value.search)
            source.handler = { Result.failure(IllegalStateException("down")) }
            model.onSearchRequested()
            advanceUntilIdle()
            assertEquals(MovieSearchState.Unavailable, model.uiState.value.search)
            assertEquals("Mine", model.uiState.value.title)
        }

    @Test
    fun `query shorter than 2 or longer than 200 after trim does not call the source`() = runTest {
        val source = ok(MovieMetadata("Alien", 1979, null))
        val model = vm(source)
        for (q in listOf("a", "  a  ", "", "x".repeat(201))) {
            model.onSearchQueryChanged(q)
            model.onSearchRequested()
            advanceUntilIdle()
        }
        assertTrue(source.queries.isEmpty())
        assertEquals(MovieSearchState.Idle, model.uiState.value.search)
    }

    @Test
    fun `choosing prefills title year and poster and never the director`() = runTest {
        val model = vm(ok())
        model.onDirectorChanged("Me")
        model.onResultSelected(MovieMetadata("Alien", 1979, poster))
        val state = model.uiState.value
        assertEquals("Alien", state.title)
        assertEquals("1979", state.year)
        assertEquals(poster, state.posterUrl)
        assertEquals("Me", state.director)
        assertEquals(MovieSearchState.Idle, state.search)
    }

    @Test
    fun `a partial result keeps the other fields and the current poster`() = runTest {
        val model = vm(ok())
        model.onYearChanged("1999")
        model.onResultSelected(MovieMetadata("Alien", 1979, poster))
        model.onYearChanged("2001")
        model.onResultSelected(MovieMetadata("Dune", null, null))
        val state = model.uiState.value
        assertEquals("Dune", state.title)
        assertEquals("2001", state.year)
        assertEquals(poster, state.posterUrl)
    }

    @Test
    fun `a non-allowlisted poster is not kept`() = runTest {
        val model = vm(ok())
        model.onResultSelected(MovieMetadata("Alien", 1979, "https://evil.example/x.jpg"))
        assertNull(model.uiState.value.posterUrl)
        assertEquals("Alien", model.uiState.value.title)
    }

    @Test
    fun `remove poster after choosing clears it and saving stores the poster`() = runTest {
        val model = vm(ok())
        model.onResultSelected(MovieMetadata("Alien", 1979, poster))
        model.onSaveRequested()
        advanceUntilIdle()
        assertEquals(poster, repository.stored.single().posterUrl)
        model.onPosterCleared()
        assertNull(model.uiState.value.posterUrl)
    }

    @Test
    fun `a stale response of an older query does not overwrite a newer one`() = runTest {
        val first = CompletableDeferred<Result<List<MovieMetadata>>>()
        val newer = MovieMetadata("Newer", 2000, null)
        val source = Source { q ->
            if (q == "old query") first.await() else Result.success(listOf(newer))
        }
        val model = vm(source)
        model.onSearchQueryChanged("old query")
        model.onSearchRequested()
        model.onSearchQueryChanged("new query")
        model.onSearchRequested()
        advanceUntilIdle()
        first.complete(Result.success(listOf(MovieMetadata("Old", 1990, null))))
        advanceUntilIdle()
        assertEquals(MovieSearchState.Results(listOf(newer)), model.uiState.value.search)
    }
}

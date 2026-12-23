package com.librosleidos.ui.movies

import app.cash.turbine.test
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.port.MovieRepository
import com.librosleidos.domain.usecase.DeleteEntryUseCase
import com.librosleidos.domain.usecase.FakeMovieRepository
import com.librosleidos.domain.usecase.GetEntriesUseCase
import com.librosleidos.ui.MainDispatcherRule
import com.librosleidos.ui.list.SearchUiState
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * Movies-section task 8.1 (design D14): the movie library ViewModel over a
 * fake [MovieRepository] and a fixed clock. Spec: movie-library "Sort
 * Movies", "Filter Movies by Date Range", "Filter Movies by Minimum Rating",
 * "Search Movies", "Delete Movie Entry".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MovieListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2025, 3, 10)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    private fun movie(id: String, title: String, director: String, rating: Int?, daysAgo: Long) =
        Movie(
            id = id,
            title = title,
            director = director,
            year = 2023,
            rating = rating?.let(::Rating),
            review = "",
            dateWatched = today.minusDays(daysAgo)
        )

    private fun viewModel(repository: MovieRepository) = MovieListViewModel(
        GetEntriesUseCase(repository, clock),
        DeleteEntryUseCase(repository)
    )

    /** Counts `observe` calls, so typing can be shown not to re-query. */
    private class CountingRepository(private val delegate: FakeMovieRepository) :
        MovieRepository by delegate {
        var observeCalls = 0
            private set

        override fun observe(
            sort: BookSort,
            minRating: Int?,
            fromEpochDay: Long?,
            status: EntryStatus
        ) = delegate.observe(sort, minRating, fromEpochDay, status).also { observeCalls++ }
    }

    private val dune = movie("1", "Dune: Part Two", "Denis Villeneuve", 9, 10)
    private val pastLives = movie("2", "Past Lives", "Celine Song", 8, 40)
    private val napoleon = movie("3", "Napoleon", "Ridley Scott", 4, 20)

    @Test
    fun `defaults are All Time, Date and All with every movie by date watched`() = runTest {
        val vm = viewModel(FakeMovieRepository(seed = listOf(pastLives, dune, napoleon)))

        vm.uiState.test {
            val state = awaitItem()
            assertEquals(DateRangeFilter.ALL_TIME, state.dateRange)
            assertEquals(BookSort.DATE_FINISHED_DESC, state.sort)
            assertEquals(MinRatingFilter.ALL, state.minRating)
            assertEquals(listOf("1", "3", "2"), state.movies.map { it.id })
            assertEquals(3, state.totalCount)
            assertEquals(false, state.isLoading)
            assertEquals(false, state.isEmpty)
            assertEquals(false, state.isSearchActive)
            assertNull(state.pendingDeleteId)
        }
    }

    @Test
    fun `no movies yields the empty state without loading`() = runTest {
        val vm = viewModel(FakeMovieRepository())

        vm.uiState.test {
            val state = awaitItem()
            assertEquals(true, state.isEmpty)
            assertEquals(false, state.isLoading)
        }
    }

    @Test
    fun `rating sort puts the highest first`() = runTest {
        val vm = viewModel(FakeMovieRepository(seed = listOf(pastLives, dune, napoleon)))

        vm.uiState.test {
            awaitItem()
            vm.onSortSelected(BookSort.RATING_DESC)
            val state = expectMostRecentItem()
            assertEquals(BookSort.RATING_DESC, state.sort)
            assertEquals(listOf("1", "2", "3"), state.movies.map { it.id })
        }
    }

    @Test
    fun `last month keeps the movie watched 10 days ago only`() = runTest {
        val old = movie("4", "Old", "Someone", 7, 40)
        val vm = viewModel(FakeMovieRepository(seed = listOf(dune, old)))

        vm.uiState.test {
            awaitItem()
            vm.onDateRangeSelected(DateRangeFilter.LAST_MONTH)
            val state = expectMostRecentItem()
            assertEquals(DateRangeFilter.LAST_MONTH, state.dateRange)
            assertEquals(listOf("1"), state.movies.map { it.id })
            assertEquals(1, state.totalCount)
        }
    }

    @Test
    fun `eight plus keeps the in-range size as the total`() = runTest {
        val unrated = movie("4", "Unrated", "Someone", null, 5)
        val vm = viewModel(FakeMovieRepository(seed = listOf(dune, pastLives, napoleon, unrated)))

        vm.uiState.test {
            awaitItem()
            vm.onMinRatingSelected(MinRatingFilter.EIGHT_PLUS)
            val state = expectMostRecentItem()
            assertEquals(MinRatingFilter.EIGHT_PLUS, state.minRating)
            assertEquals(listOf("1", "2"), state.movies.map { it.id })
            assertEquals(4, state.totalCount)
        }
    }

    @Test
    fun `searching villeneuve narrows by director without re-querying and close restores`() =
        runTest {
            val repository = CountingRepository(
                FakeMovieRepository(seed = listOf(dune, pastLives, napoleon))
            )
            val vm = viewModel(repository)
            assertEquals(SearchUiState(), vm.searchState.value)

            vm.uiState.test {
                awaitItem()
                val calls = repository.observeCalls
                vm.onSearchOpened()
                assertEquals(SearchUiState(isOpen = true), vm.searchState.value)
                vm.onSearchQueryChanged("villeneuve")
                val state = expectMostRecentItem()
                assertEquals(listOf("1"), state.movies.map { it.id })
                assertEquals(true, state.isSearchActive)
                assertEquals(3, state.totalCount)
                assertEquals(calls, repository.observeCalls)

                vm.onSearchClosed()
                assertEquals(SearchUiState(), vm.searchState.value)
                val restored = expectMostRecentItem()
                assertEquals(false, restored.isSearchActive)
                assertEquals(listOf("1", "3", "2"), restored.movies.map { it.id })
                assertEquals(calls, repository.observeCalls)
            }
        }

    @Test
    fun `the year is not searched`() = runTest {
        val vm = viewModel(FakeMovieRepository(seed = listOf(dune, pastLives)))

        vm.uiState.test {
            awaitItem()
            vm.onSearchQueryChanged("2023")
            val state = expectMostRecentItem()
            assertEquals(true, state.isEmpty)
            assertEquals(true, state.isSearchActive)
            assertEquals(2, state.totalCount)
        }
    }

    @Test
    fun `delete requested then cancelled keeps the movie`() = runTest {
        val repository = FakeMovieRepository(seed = listOf(napoleon))
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onDeleteRequested("3")
            assertEquals("3", awaitItem().pendingDeleteId)
            vm.onDeleteCancelled()
            val state = awaitItem()
            assertNull(state.pendingDeleteId)
            assertEquals(listOf("3"), state.movies.map { it.id })
            assertEquals(listOf(napoleon), repository.stored)
        }
    }

    @Test
    fun `delete confirmed removes the movie`() = runTest {
        val repository = FakeMovieRepository(seed = listOf(napoleon, dune))
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onDeleteRequested("3")
            awaitItem()
            vm.onDeleteConfirmed()
            val state = expectMostRecentItem()
            assertNull(state.pendingDeleteId)
            assertEquals(listOf("1"), state.movies.map { it.id })
            assertEquals(listOf(dune), repository.stored)
        }
    }

    @Test
    fun `confirming with nothing pending deletes nothing`() = runTest {
        val repository = FakeMovieRepository(seed = listOf(napoleon))
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onDeleteConfirmed()
            expectNoEvents()
            assertEquals(listOf(napoleon), repository.stored)
        }
    }
}

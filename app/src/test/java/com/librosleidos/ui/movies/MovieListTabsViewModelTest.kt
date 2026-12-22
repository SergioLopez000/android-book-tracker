package com.librosleidos.ui.movies

import app.cash.turbine.test
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.usecase.DeleteEntryUseCase
import com.librosleidos.domain.usecase.FakeMovieRepository
import com.librosleidos.domain.usecase.GetEntriesUseCase
import com.librosleidos.ui.MainDispatcherRule
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * want-to-read task 6.1 (design D6, D10), the movie twin of
 * `BookListTabsViewModelTest`. Spec: movie-library "Movie Library Tabs",
 * "Want to Watch Tab", "Search Movies Within the Current Tab". S7, S9, S16.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MovieListTabsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun watched(id: String, title: String, rating: Int?, daysAgo: Long) = Movie(
        id = id,
        title = title,
        director = "Director $id",
        year = 2023,
        rating = rating?.let(::Rating),
        review = "",
        dateWatched = LocalDate.now().minusDays(daysAgo)
    )

    private fun wish(id: String, title: String, addedAt: Instant?, director: String = "") = Movie(
        id = id,
        title = title,
        director = director,
        year = 2023,
        rating = null,
        review = "",
        dateWatched = null,
        status = EntryStatus.WISHLIST,
        addedAt = addedAt
    )

    private val monday = Instant.parse("2026-01-05T10:00:00Z")
    private val tuesday = Instant.parse("2026-01-06T10:00:00Z")
    private val wednesday = Instant.parse("2026-01-07T10:00:00Z")

    private fun viewModel(repository: FakeMovieRepository) =
        MovieListViewModel(GetEntriesUseCase(repository), DeleteEntryUseCase(repository))

    @Test
    fun `starts on Watched showing only watched movies`() = runTest {
        val repository = FakeMovieRepository(
            seed = listOf(watched("p", "Past Lives", 8, 1), wish("d", "Perfect Days", monday))
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            val state = awaitItem()
            assertEquals(EntryStatus.FINISHED, state.status)
            assertEquals(listOf("Past Lives"), state.movies.map { it.title })
            assertEquals(EntryStatus.FINISHED, repository.lastRequestedStatus)
        }
    }

    @Test
    fun `selecting Want to watch shows the queue oldest added first, unstamped last`() = runTest {
        val repository = FakeMovieRepository(
            seed = listOf(
                watched("p", "Past Lives", 8, 1),
                wish("z", "Zodiac", null),
                wish("m", "Monster", wednesday),
                wish("a", "Alien", null),
                wish("f", "aftersun", tuesday),
                wish("t", "Tár", monday)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onTabSelected(EntryStatus.WISHLIST)
            val state = expectMostRecentItem()
            assertEquals(EntryStatus.WISHLIST, state.status)
            assertEquals(
                listOf("Tár", "aftersun", "Monster", "Alien", "Zodiac"),
                state.movies.map { it.title }
            )
            assertEquals(5, state.totalCount)
            assertEquals(false, state.isEmpty)
            assertEquals(EntryStatus.WISHLIST, repository.lastRequestedStatus)
        }
    }

    @Test
    fun `the wishlist ignores 8+ and Last Year and switching back restores them`() = runTest {
        val repository = FakeMovieRepository(
            seed = listOf(
                watched("p", "Past Lives", 9, 10),
                watched("o", "Old nine", 9, 400),
                watched("l", "Low", 3, 5),
                wish("d", "Perfect Days", monday)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onMinRatingSelected(MinRatingFilter.EIGHT_PLUS)
            vm.onDateRangeSelected(DateRangeFilter.LAST_YEAR)
            vm.onSortSelected(BookSort.RATING_DESC)
            assertEquals(listOf("Past Lives"), expectMostRecentItem().movies.map { it.title })

            vm.onTabSelected(EntryStatus.WISHLIST)
            val wishlist = expectMostRecentItem()
            assertEquals(listOf("Perfect Days"), wishlist.movies.map { it.title })
            assertEquals(1, wishlist.totalCount)
            assertEquals(MinRatingFilter.EIGHT_PLUS, wishlist.minRating)
            assertEquals(DateRangeFilter.LAST_YEAR, wishlist.dateRange)
            assertEquals(BookSort.RATING_DESC, wishlist.sort)
            assertNull(repository.lastRequestedMinRating)
            assertNull(repository.lastRequestedFromEpochDay)

            vm.onTabSelected(EntryStatus.FINISHED)
            val back = expectMostRecentItem()
            assertEquals(EntryStatus.FINISHED, back.status)
            assertEquals(MinRatingFilter.EIGHT_PLUS, back.minRating)
            assertEquals(DateRangeFilter.LAST_YEAR, back.dateRange)
            assertEquals(listOf("Past Lives"), back.movies.map { it.title })
            assertEquals(2, back.totalCount)
        }
    }

    @Test
    fun `searching wenders on Want to watch finds only the wishlist movie by Wim Wenders`() =
        runTest {
            val repository = FakeMovieRepository(
                seed = listOf(
                    watched("w", "Paris, Texas", 9, 1).copy(director = "Wim Wenders"),
                    wish("d", "Perfect Days", tuesday, director = "Wim Wenders"),
                    wish("s", "Petite Maman", monday, director = "Céline Sciamma")
                )
            )
            val vm = viewModel(repository)

            vm.uiState.test {
                awaitItem()
                vm.onSearchOpened()
                vm.onSearchQueryChanged("wenders")
                assertEquals(listOf("Paris, Texas"), expectMostRecentItem().movies.map { it.title })

                vm.onTabSelected(EntryStatus.WISHLIST)
                val wishlist = expectMostRecentItem()
                assertEquals("wenders", vm.searchState.value.query)
                assertEquals(true, vm.searchState.value.isOpen)
                assertEquals(listOf("Perfect Days"), wishlist.movies.map { it.title })
                assertEquals(true, wishlist.isSearchActive)
                assertEquals(2, wishlist.totalCount)
            }
        }

    @Test
    fun `the wishlist search keeps the queue order and reports no match`() = runTest {
        val repository = FakeMovieRepository(
            seed = listOf(
                wish("u", "Mon unstamped", null),
                wish("t", "monster", tuesday),
                wish("m", "Mona Lisa", monday),
                wish("b", "Blue", wednesday)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onTabSelected(EntryStatus.WISHLIST)
            vm.onSearchQueryChanged("mon")
            val state = expectMostRecentItem()
            assertEquals(
                listOf("Mona Lisa", "monster", "Mon unstamped"),
                state.movies.map { it.title }
            )
            assertEquals(4, state.totalCount)

            vm.onSearchQueryChanged("zzz")
            val none = expectMostRecentItem()
            assertEquals(true, none.isEmpty)
            assertEquals(true, none.isSearchActive)
            assertEquals(4, none.totalCount)
        }
    }

    @Test
    fun `an empty wishlist is empty while the Watched tab has movies`() = runTest {
        val vm = viewModel(FakeMovieRepository(seed = listOf(watched("p", "Past Lives", 8, 1))))

        vm.uiState.test {
            awaitItem()
            vm.onTabSelected(EntryStatus.WISHLIST)
            val state = expectMostRecentItem()
            assertEquals(true, state.isEmpty)
            assertEquals(0, state.totalCount)
        }
    }

    @Test
    fun `the selected tab survives a resubscription and a new ViewModel starts on Watched`() =
        runTest {
            val repository = FakeMovieRepository(
                seed = listOf(watched("p", "Past Lives", 8, 1), wish("d", "Perfect Days", monday))
            )
            val vm = viewModel(repository)
            vm.uiState.test {
                awaitItem()
                vm.onTabSelected(EntryStatus.WISHLIST)
                expectMostRecentItem()
            }

            // A configuration change re-collects the same ViewModel.
            vm.uiState.test {
                val state = expectMostRecentItem()
                assertEquals(EntryStatus.WISHLIST, state.status)
                assertEquals(listOf("Perfect Days"), state.movies.map { it.title })
            }

            viewModel(repository).uiState.test {
                val fresh = awaitItem()
                assertEquals(EntryStatus.FINISHED, fresh.status)
                assertEquals(listOf("Past Lives"), fresh.movies.map { it.title })
            }
        }
}

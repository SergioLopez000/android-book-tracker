package com.librosleidos.ui.list

import app.cash.turbine.test
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.usecase.DeleteBookUseCase
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.GetBooksUseCase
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
 * want-to-read task 5.1 (design D6, D10). Spec: book-library "Library Tabs",
 * "Want to Read Tab", "Search Within the Current Tab". S7, S9, S16.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BookListTabsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun read(id: String, title: String, rating: Int?, daysAgo: Long) = Book(
        id = id,
        title = title,
        author = "Author $id",
        coverUrl = null,
        rating = rating?.let(::Rating),
        review = "",
        dateFinished = LocalDate.now().minusDays(daysAgo)
    )

    private fun wish(id: String, title: String, addedAt: Instant?) = Book(
        id = id,
        title = title,
        author = "Author $id",
        coverUrl = null,
        rating = null,
        review = "",
        dateFinished = null,
        status = EntryStatus.WISHLIST,
        addedAt = addedAt
    )

    private val monday = Instant.parse("2026-01-05T10:00:00Z")
    private val tuesday = Instant.parse("2026-01-06T10:00:00Z")
    private val wednesday = Instant.parse("2026-01-07T10:00:00Z")

    private fun viewModel(repository: FakeBookRepository) =
        BookListViewModel(GetBooksUseCase(repository), DeleteBookUseCase(repository))

    @Test
    fun `starts on Read showing only read books`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(read("d", "Dune", 9, 1), wish("k", "Kindred", monday))
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            val state = awaitItem()
            assertEquals(EntryStatus.FINISHED, state.status)
            assertEquals(listOf("Dune"), state.books.map { it.title })
            assertEquals(EntryStatus.FINISHED, repository.lastRequestedStatus)
        }
    }

    @Test
    fun `selecting Want to read shows only wishlist books oldest added first, unstamped last`() =
        runTest {
            val repository = FakeBookRepository(
                seed = listOf(
                    read("d", "Dune", 9, 1),
                    wish("z", "Zami", null),
                    wish("b", "Beloved", wednesday),
                    wish("a", "Anansi", null),
                    wish("k", "kindred", tuesday),
                    wish("n", "Annihilation", monday)
                )
            )
            val vm = viewModel(repository)

            vm.uiState.test {
                awaitItem()
                vm.onTabSelected(EntryStatus.WISHLIST)
                val state = expectMostRecentItem()
                assertEquals(EntryStatus.WISHLIST, state.status)
                assertEquals(
                    listOf("Annihilation", "kindred", "Beloved", "Anansi", "Zami"),
                    state.books.map { it.title }
                )
                assertEquals(5, state.totalCount)
                assertEquals(false, state.isEmpty)
                assertEquals(EntryStatus.WISHLIST, repository.lastRequestedStatus)
            }
        }

    @Test
    fun `the wishlist ignores 8+ and Last Year and switching back restores them`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(
                read("d", "Dune", 9, 10),
                read("o", "Old nine", 9, 400),
                read("l", "Low", 3, 5),
                wish("k", "Kindred", monday)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onMinRatingSelected(MinRatingFilter.EIGHT_PLUS)
            vm.onDateRangeSelected(DateRangeFilter.LAST_YEAR)
            vm.onSortSelected(BookSort.RATING_DESC)
            assertEquals(listOf("Dune"), expectMostRecentItem().books.map { it.title })

            vm.onTabSelected(EntryStatus.WISHLIST)
            val wishlist = expectMostRecentItem()
            assertEquals(listOf("Kindred"), wishlist.books.map { it.title })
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
            assertEquals(listOf("Dune"), back.books.map { it.title })
            assertEquals(2, back.totalCount)
        }
    }

    @Test
    fun `the search narrows the current tab only and survives a tab switch`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(
                read("d", "Dune", 9, 1),
                wish("m", "Dune Messiah", tuesday),
                wish("k", "Kindred", monday)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onSearchOpened()
            vm.onSearchQueryChanged("dune")
            assertEquals(listOf("Dune"), expectMostRecentItem().books.map { it.title })

            vm.onTabSelected(EntryStatus.WISHLIST)
            val wishlist = expectMostRecentItem()
            assertEquals("dune", vm.searchState.value.query)
            assertEquals(true, vm.searchState.value.isOpen)
            assertEquals(listOf("Dune Messiah"), wishlist.books.map { it.title })
            assertEquals(true, wishlist.isSearchActive)
            assertEquals(2, wishlist.totalCount)
        }
    }

    @Test
    fun `the wishlist search keeps the queue order and reports no match`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(
                wish("u", "Kind unstamped", null),
                wish("t", "kind of blue", tuesday),
                wish("m", "Kindred", monday),
                wish("b", "Beloved", wednesday)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onTabSelected(EntryStatus.WISHLIST)
            vm.onSearchQueryChanged("kind")
            val state = expectMostRecentItem()
            assertEquals(
                listOf("Kindred", "kind of blue", "Kind unstamped"),
                state.books.map { it.title }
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
    fun `an empty wishlist is empty while the Read tab has books`() = runTest {
        val vm = viewModel(FakeBookRepository(seed = listOf(read("d", "Dune", 9, 1))))

        vm.uiState.test {
            awaitItem()
            vm.onTabSelected(EntryStatus.WISHLIST)
            val state = expectMostRecentItem()
            assertEquals(true, state.isEmpty)
            assertEquals(0, state.totalCount)
        }
    }

    @Test
    fun `the selected tab survives a resubscription and a new ViewModel starts on Read`() =
        runTest {
            val repository = FakeBookRepository(
                seed = listOf(read("d", "Dune", 9, 1), wish("k", "Kindred", monday))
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
                assertEquals(listOf("Kindred"), state.books.map { it.title })
            }

            viewModel(repository).uiState.test {
                val fresh = awaitItem()
                assertEquals(EntryStatus.FINISHED, fresh.status)
                assertEquals(listOf("Dune"), fresh.books.map { it.title })
            }
        }
}

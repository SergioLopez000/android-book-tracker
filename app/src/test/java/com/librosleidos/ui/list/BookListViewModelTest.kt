package com.librosleidos.ui.list

import app.cash.turbine.test
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.usecase.DeleteBookUseCase
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.GetBooksUseCase
import com.librosleidos.ui.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * Task 5.2 (design: Data Flow — BookListRoute ← StateFlow ←
 * BookListViewModel ← GetBooksUseCase). Spec: "List Read Books",
 * "Sort Book List", "Filter by Minimum Rating", "Delete confirmed",
 * "Delete cancelled".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BookListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun book(id: Int, title: String, rating: Int?, daysAgo: Long) = Book(
        id = id.toString(),
        title = title,
        author = "Author $id",
        coverUrl = null,
        rating = rating?.let(::Rating),
        review = "",
        dateFinished = LocalDate.now().minusDays(daysAgo)
    )

    private fun viewModel(repository: FakeBookRepository) =
        BookListViewModel(GetBooksUseCase(repository), DeleteBookUseCase(repository))

    @Test
    fun `books present are exposed and isEmpty is false`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(book(1, "Dune", 9, 1), book(2, "Neuromancer", 7, 2))
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            val state = awaitItem()
            assertEquals(2, state.books.size)
            assertEquals(false, state.isLoading)
            assertEquals(false, state.isEmpty)
        }
    }

    @Test
    fun `no persisted books yields isEmpty true`() = runTest {
        val vm = viewModel(FakeBookRepository())

        vm.uiState.test {
            val state = awaitItem()
            assertEquals(true, state.isEmpty)
            assertEquals(false, state.isLoading)
        }
    }

    @Test
    fun `selecting a sort re-queries the repository with the new sort`() = runTest {
        val repository = FakeBookRepository(seed = listOf(book(1, "Dune", 9, 1)))
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onSortSelected(BookSort.RATING_DESC)
            val state = awaitItem()
            assertEquals(BookSort.RATING_DESC, state.sort)
            assertEquals(BookSort.RATING_DESC, repository.lastRequestedSort)
        }
    }

    @Test
    fun `rating sort orders highest first, unrated last, ties most recent first, date restores`() =
        runTest {
            val repository = FakeBookRepository(
                seed = listOf(
                    book(1, "Unrated new", null, 1),
                    book(2, "Seven old", 7, 9),
                    book(3, "Nine", 9, 6),
                    book(4, "Seven new", 7, 3),
                    book(5, "Unrated old", null, 12)
                )
            )
            val vm = viewModel(repository)

            vm.uiState.test {
                val initial = awaitItem()
                assertEquals(BookSort.DATE_FINISHED_DESC, initial.sort)
                val byDate = listOf("Unrated new", "Seven new", "Nine", "Seven old", "Unrated old")
                assertEquals(byDate, initial.books.map { it.title })

                vm.onSortSelected(BookSort.RATING_DESC)
                val byRating = awaitItem()
                assertEquals(BookSort.RATING_DESC, byRating.sort)
                assertEquals(
                    listOf("Nine", "Seven new", "Seven old", "Unrated new", "Unrated old"),
                    byRating.books.map { it.title }
                )
                assertEquals(5, byRating.totalCount)

                vm.onSortSelected(BookSort.DATE_FINISHED_DESC)
                val back = awaitItem()
                assertEquals(BookSort.DATE_FINISHED_DESC, back.sort)
                assertEquals(byDate, back.books.map { it.title })
            }
        }

    @Test
    fun `rating sort combines with FIVE_PLUS and last month and keeps the total count`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(
                book(1, "Six recent", 6, 1),
                book(2, "Nine", 9, 5),
                book(3, "Unrated", null, 2),
                book(4, "Low", 3, 3),
                book(5, "Ten old", 10, 400)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onMinRatingSelected(MinRatingFilter.FIVE_PLUS)
            expectMostRecentItem()
            vm.onDateRangeSelected(DateRangeFilter.LAST_MONTH)
            expectMostRecentItem()
            vm.onSortSelected(BookSort.RATING_DESC)
            val state = expectMostRecentItem()
            assertEquals(BookSort.RATING_DESC, state.sort)
            assertEquals(MinRatingFilter.FIVE_PLUS, state.minRating)
            assertEquals(DateRangeFilter.LAST_MONTH, state.dateRange)
            assertEquals(listOf("Nine", "Six recent"), state.books.map { it.title })
            assertEquals(4, state.totalCount)
        }
    }

    @Test
    fun `the minimum rating starts at ALL, EIGHT_PLUS re-queries and ALL shows unrated again`() =
        runTest {
            val repository = FakeBookRepository(
                seed = listOf(
                    book(1, "Seven", 7, 1),
                    book(2, "Eight", 8, 2),
                    book(3, "Ten", 10, 3),
                    book(4, "Unrated", null, 4)
                )
            )
            val vm = viewModel(repository)

            vm.uiState.test {
                val initial = awaitItem()
                assertEquals(MinRatingFilter.ALL, initial.minRating)
                assertEquals(4, initial.books.size)
                assertEquals(4, initial.totalCount)
                assertNull(repository.lastRequestedMinRating)

                vm.onMinRatingSelected(MinRatingFilter.EIGHT_PLUS)
                val eightPlus = expectMostRecentItem()
                assertEquals(MinRatingFilter.EIGHT_PLUS, eightPlus.minRating)
                assertEquals(listOf("Eight", "Ten"), eightPlus.books.map { it.title })
                assertEquals(4, eightPlus.totalCount)
                assertEquals(false, eightPlus.isEmpty)
                assertEquals(8, repository.lastRequestedMinRating)

                vm.onMinRatingSelected(MinRatingFilter.ALL)
                val all = awaitItem()
                assertEquals(MinRatingFilter.ALL, all.minRating)
                assertEquals(
                    listOf("Seven", "Eight", "Ten", "Unrated"),
                    all.books.map { it.title }
                )
                assertEquals(4, all.totalCount)
                assertNull(repository.lastRequestedMinRating)
            }
        }

    @Test
    fun `the total count is the books in the date range while FIVE_PLUS shows fewer`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(
                book(1, "A", 3, 1),
                book(2, "B", 5, 2),
                book(3, "C", 6, 3),
                book(4, "D", null, 4),
                book(5, "E", 9, 5)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onMinRatingSelected(MinRatingFilter.FIVE_PLUS)
            val state = expectMostRecentItem()
            assertEquals(MinRatingFilter.FIVE_PLUS, state.minRating)
            assertEquals(listOf("B", "C", "E"), state.books.map { it.title })
            assertEquals(5, state.totalCount)
        }
    }

    @Test
    fun `EIGHT_PLUS with no match yields an empty list keeping the total count`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(book(1, "Low", 4, 1), book(2, "Mid", 7, 2))
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onMinRatingSelected(MinRatingFilter.EIGHT_PLUS)
            val state = expectMostRecentItem()
            assertEquals(MinRatingFilter.EIGHT_PLUS, state.minRating)
            assertEquals(true, state.isEmpty)
            assertEquals(2, state.totalCount)
            assertEquals(false, state.isLoading)
        }
    }

    @Test
    fun `delete request sets pendingDeleteId without deleting yet`() = runTest {
        val repository = FakeBookRepository(seed = listOf(book(1, "Dune", 9, 1)))
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onDeleteRequested("1")
            val state = awaitItem()
            assertEquals("1", state.pendingDeleteId)
            assertNull(repository.lastDeletedId)
            assertEquals(1, state.books.size)
        }
    }

    @Test
    fun `confirming delete removes the book and clears the pending id`() = runTest {
        val repository = FakeBookRepository(seed = listOf(book(1, "Dune", 9, 1)))
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onDeleteRequested("1")
            awaitItem()
            vm.onDeleteConfirmed()
            // pendingDeleteId clears synchronously; the repository update
            // (and resulting books list change) lands in a follow-up emission.
            awaitItem()
            val state = awaitItem()
            assertNull(state.pendingDeleteId)
            assertEquals("1", repository.lastDeletedId)
            assertEquals(0, state.books.size)
        }
    }

    @Test
    fun `cancelling delete clears the pending id and leaves the book untouched`() = runTest {
        val repository = FakeBookRepository(seed = listOf(book(1, "Dune", 9, 1)))
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onDeleteRequested("1")
            awaitItem()
            vm.onDeleteCancelled()
            val state = awaitItem()
            assertNull(state.pendingDeleteId)
            assertNull(repository.lastDeletedId)
            assertEquals(1, state.books.size)
        }
    }

    @Test
    fun `minimum rating 5 and last month combine with AND and hide unrated books`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(
                book(1, "Recent high", 8, 2),
                book(2, "Recent low", 4, 3),
                book(3, "Recent unrated", null, 1),
                book(4, "Old high", 10, 400)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            assertEquals(MinRatingFilter.ALL, awaitItem().minRating)
            vm.onMinRatingSelected(MinRatingFilter.FIVE_PLUS)
            expectMostRecentItem()
            vm.onDateRangeSelected(DateRangeFilter.LAST_MONTH)
            val state = expectMostRecentItem()
            assertEquals(MinRatingFilter.FIVE_PLUS, state.minRating)
            assertEquals(listOf("Recent high"), state.books.map { it.title })
            assertEquals(3, state.totalCount)
            assertEquals(5, repository.lastRequestedMinRating)

            vm.onMinRatingSelected(MinRatingFilter.ALL)
            val all = awaitItem()
            assertEquals(MinRatingFilter.ALL, all.minRating)
            assertEquals(
                setOf("Recent high", "Recent low", "Recent unrated"),
                all.books.map { it.title }.toSet()
            )
            assertEquals(3, all.totalCount)
        }
    }

    @Test
    fun `setting a date range filter filters the list`() = runTest {
        val repository = FakeBookRepository(
            seed = listOf(
                book(1, "Recent", 10, 2),
                book(2, "Last Month", 10, 40),
                book(3, "Older", 10, 400)
            )
        )
        val vm = viewModel(repository)

        vm.uiState.test {
            val initial = awaitItem()
            assertEquals(com.librosleidos.domain.model.DateRangeFilter.ALL_TIME, initial.dateRange)
            assertEquals(3, initial.books.size)

            vm.onDateRangeSelected(com.librosleidos.domain.model.DateRangeFilter.LAST_MONTH)
            val stateMonth = awaitItem()
            assertEquals(
                com.librosleidos.domain.model.DateRangeFilter.LAST_MONTH,
                stateMonth.dateRange
            )
            assertEquals(setOf("Recent"), stateMonth.books.map { it.title }.toSet())

            vm.onDateRangeSelected(com.librosleidos.domain.model.DateRangeFilter.LAST_YEAR)
            val stateYear = awaitItem()
            assertEquals(
                com.librosleidos.domain.model.DateRangeFilter.LAST_YEAR,
                stateYear.dateRange
            )
            assertEquals(setOf("Recent", "Last Month"), stateYear.books.map { it.title }.toSet())
        }
    }

    @Test
    fun `deleting a book passes its full string id to the repository`() = runTest {
        val uuid = "3f2b8c1e-9a4d-4f6b-8e21-5c7d0a9b1234"
        val repository = FakeBookRepository(seed = listOf(book(1, "Dune", 9, 1).copy(id = uuid)))
        val vm = viewModel(repository)

        vm.uiState.test {
            awaitItem()
            vm.onDeleteRequested(uuid)
            assertEquals(uuid, awaitItem().pendingDeleteId)
            vm.onDeleteConfirmed()
            awaitItem()
            assertEquals(0, awaitItem().books.size)
            assertEquals(uuid, repository.lastDeletedId)
        }
    }
}

package com.librosleidos.ui.stats

import app.cash.turbine.test
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.FakeMovieRepository
import com.librosleidos.domain.usecase.GetEntryStatsUseCase
import com.librosleidos.ui.MainDispatcherRule
import com.librosleidos.ui.stats.StatsUiState.Companion.MIN_BAR_FRACTION
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Reading-stats task 2.2 (design D8). Spec: library-statistics "Proportional
 * Bars", "Empty Statistics", "Separate Book and Movie Statistics" (S1, S2, S6).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun book(id: String, date: String) =
        Book(id, "t$id", "a", null, null, "", LocalDate.parse(date))

    private fun books(year: Int, count: Int) = List(count) { book("$year-$it", "$year-03-01") }

    private fun viewModel(repository: FakeBookRepository) =
        StatsViewModel(GetEntryStatsUseCase(repository))

    @Test
    fun `starts loading then shows the rows`() = runTest {
        val vm = viewModel(FakeBookRepository(books(2024, 2)))

        vm.uiState.test {
            val first = awaitItem()
            if (first.isLoading) {
                assertTrue(first.rows.isEmpty())
            }
            val loaded = if (first.isLoading) awaitItem() else first
            assertFalse(loaded.isLoading)
            assertEquals(listOf(2024), loaded.rows.map { it.year })
            assertEquals(2, loaded.rows.single().count)
        }
    }

    @Test
    fun `initial state is loading and not empty`() {
        val state = StatsUiState()
        assertTrue(state.isLoading)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `fractions are relative to the busiest year`() = runTest {
        val vm = viewModel(FakeBookRepository(books(2024, 12) + books(2023, 6) + books(2020, 1)))

        vm.uiState.test {
            var state = awaitItem()
            while (state.isLoading) state = awaitItem()
            assertEquals(listOf(2024, 2023, 2020), state.rows.map { it.year })
            assertEquals(listOf(12, 6, 1), state.rows.map { it.count })
            assertEquals(1.0f, state.rows[0].fraction, 0.0001f)
            assertEquals(0.5f, state.rows[1].fraction, 0.0001f)
            assertEquals(1f / 12, state.rows[2].fraction, 0.0001f)
            assertTrue(state.rows[2].fraction >= MIN_BAR_FRACTION)
        }
    }

    @Test
    fun `a single year fills the track`() = runTest {
        val vm = viewModel(FakeBookRepository(books(2024, 3)))

        vm.uiState.test {
            var state = awaitItem()
            while (state.isLoading) state = awaitItem()
            assertEquals(1.0f, state.rows.single().fraction, 0.0001f)
        }
    }

    @Test
    fun `smallest year keeps the minimum fraction`() {
        assertEquals(MIN_BAR_FRACTION, barFraction(1, 100), 0.0001f)
        assertEquals(0.02f, MIN_BAR_FRACTION, 0.0001f)
        assertEquals(0.25f, barFraction(3, 12), 0.0001f)
    }

    @Test
    fun `no entries is empty and not loading`() = runTest {
        val vm = viewModel(FakeBookRepository())

        vm.uiState.test {
            var state = awaitItem()
            while (state.isLoading) state = awaitItem()
            assertTrue(state.rows.isEmpty())
            assertTrue(state.isEmpty)
        }
    }

    @Test
    fun `adding an entry updates the rows`() = runTest {
        val repository = FakeBookRepository(books(2024, 2))
        val vm = viewModel(repository)

        vm.uiState.test {
            var state = awaitItem()
            while (state.isLoading) state = awaitItem()
            assertEquals(2, state.rows.single().count)

            repository.save(book("new", "2024-05-05"))

            assertEquals(3, awaitItem().rows.single().count)
        }
    }

    @Test
    fun `works for movies`() = runTest {
        val movie = Movie("1", "t", "d", null, null, "", LocalDate.parse("2022-02-02"))
        val vm = StatsViewModel(GetEntryStatsUseCase(FakeMovieRepository(listOf(movie))))

        vm.uiState.test {
            var state = awaitItem()
            while (state.isLoading) state = awaitItem()
            assertEquals(listOf(2022), state.rows.map { it.year })
        }
    }
}

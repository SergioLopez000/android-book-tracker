package com.librosleidos.ui.lists

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.usecase.FakeMovieRepository
import com.librosleidos.domain.usecase.LeaveOrRemoveMemberUseCase
import com.librosleidos.ui.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

/** Spec shared-book-lists: Movies Are Copies, Movie List Detail (search the list's movies). */
class MovieListDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val me = Member("u1", "Reader u1")
    private val dune = movie("m1", "Dune: Part Two", "Denis Villeneuve", LocalDate.of(2026, 1, 15))
    private val pastLives = movie("m2", "Past Lives", "Celine Song", LocalDate.of(2026, 3, 2))
    private val perfectDays = movie("m3", "Perfect Days", "Wim Wenders", LocalDate.of(2025, 6, 1))

    private val repository =
        FakeLists(lists = listOf(SharedList("l1", "Club")), members = listOf(me))
    private val listMovies = FakeMovieRepository()
    private val personalMovies = FakeMovieRepository(seed = listOf(perfectDays))

    private fun movie(id: String, title: String, director: String, watched: LocalDate) =
        Movie(id, title, director, 2024, Rating(7), "", watched)

    private fun viewModel() = ListDetailViewModel(
        listId = "l1",
        repository = repository,
        listEntries = listMovies,
        personalEntries = personalMovies,
        leaveOrRemove = LeaveOrRemoveMemberUseCase(repository),
        currentMember = { me }
    )

    @Test
    fun `shows the list movies newest watched first`() = runTest {
        listMovies.save(dune)
        listMovies.save(pastLives)

        assertEquals(listOf(pastLives, dune), viewModel().uiState.value.entries)
    }

    @Test
    fun `searching song keeps only the movie by Celine Song`() = runTest {
        listMovies.save(dune)
        listMovies.save(pastLives)
        val vm = viewModel()

        vm.onSearchQueryChanged("song")

        assertEquals(listOf(pastLives), vm.uiState.value.entries)
        assertEquals("Club", vm.uiState.value.name)
    }

    @Test
    fun `the copy picker lists personal movies only and copying saves into the list store`() =
        runTest {
            val vm = viewModel()

            vm.onCopyRequested()
            assertEquals(listOf(perfectDays), vm.uiState.value.personalEntries)
            vm.onCopyEntry("m3")

            assertEquals(perfectDays, listMovies.findById("m3"))
            assertEquals(perfectDays, personalMovies.findById("m3"))
            assertFalse(vm.uiState.value.showCopyPicker)
        }
}

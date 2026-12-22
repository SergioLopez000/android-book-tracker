package com.librosleidos.ui.movies

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.usecase.DeleteEntryUseCase
import com.librosleidos.domain.usecase.FakeMovieRepository
import com.librosleidos.domain.usecase.GetEntriesUseCase
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * want-to-read task 6.2 TRIANGULATE (design D10): the tab lives in the
 * ViewModel, so it survives a recreation of the UI and opening a movie, and
 * a new ViewModel starts on Watched. Spec: movie-library "Movie Library Tabs"
 * (Switch to Want to watch).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MovieListTabsRouteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val pastLives = Movie(
        id = "p",
        title = "Past Lives",
        director = "Celine Song",
        year = 2023,
        rating = Rating(8),
        review = "",
        dateWatched = LocalDate.of(2025, 2, 22)
    )
    private val perfectDays = Movie(
        id = "d",
        title = "Perfect Days",
        director = "Wim Wenders",
        year = 2023,
        rating = null,
        review = "",
        dateWatched = null,
        status = EntryStatus.WISHLIST,
        addedAt = Instant.parse("2026-01-05T10:00:00Z")
    )

    private val repository = FakeMovieRepository(seed = listOf(pastLives, perfectDays))

    private fun newViewModel() =
        MovieListViewModel(GetEntriesUseCase(repository), DeleteEntryUseCase(repository))

    @Test
    fun selectingWantToWatch_showsOnlyWishlistMovies_andSurvivesARecreation() {
        val viewModel = newViewModel()
        val restoration = StateRestorationTester(composeTestRule)
        restoration.setContent { MovieListRoute(viewModel = viewModel) }

        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).assertIsSelected()
        composeTestRule.onNodeWithText("Past Lives").assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).performClick()
        composeTestRule.onNodeWithText("Perfect Days").assertExists()
        composeTestRule.onNodeWithText("Past Lives").assertDoesNotExist()

        restoration.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).assertIsSelected()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).assertIsNotSelected()
        composeTestRule.onNodeWithText("Perfect Days").assertExists()
    }

    @Test
    fun openingAWishlistMovie_keepsTheTab_andANewViewModelStartsOnWatched() {
        val opened = mutableListOf<String>()
        val viewModel = newViewModel()
        viewModel.onTabSelected(EntryStatus.WISHLIST)
        composeTestRule.setContent {
            MovieListRoute(viewModel = viewModel, onMovieClicked = { opened += it })
        }

        composeTestRule.onNodeWithTag(MovieListTags.item("d")).performClick()

        assertEquals(listOf("d"), opened)
        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).assertIsSelected()
        assertEquals(EntryStatus.WISHLIST, viewModel.uiState.value.status)
        assertEquals(EntryStatus.FINISHED, newViewModel().uiState.value.status)
    }

    /**
     * want-to-read task 9.1 (design D12): "Add movie" reports the selected tab and "Mark as
     * watched" reports the movie. Spec: movie-entry "Add Movie Manually", "Mark a Movie as Watched".
     */
    @Test
    fun addReportsTheSelectedTab_andMarkAsWatchedReportsTheMovie() {
        val added = mutableListOf<EntryStatus>()
        val marked = mutableListOf<String>()
        composeTestRule.setContent {
            MovieListRoute(
                viewModel = newViewModel(),
                onAddRequested = { added += it },
                onMarkFinished = { marked += it }
            )
        }

        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.markFinishedButton("d")).performClick()

        assertEquals(listOf(EntryStatus.FINISHED, EntryStatus.WISHLIST), added)
        assertEquals(listOf("d"), marked)
    }
}

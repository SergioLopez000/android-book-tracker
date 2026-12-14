package com.librosleidos.ui.movies

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.usecase.DeleteEntryUseCase
import com.librosleidos.domain.usecase.FakeMovieRepository
import com.librosleidos.domain.usecase.GetEntriesUseCase
import com.librosleidos.ui.components.SearchTopBar
import com.librosleidos.ui.components.TopBarSearchHost
import com.librosleidos.ui.list.SearchUiState
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Movies-section task 8.2 route level (design D12, D14): [MovieListRoute]
 * inside a top-bar host, as `MainActivity` will provide it (slice 9). Spec:
 * movie-library "Search Movies" (labels, search by director, opening a movie
 * closes the search) and section-navigation "Section Titles" ("My movies").
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2000dp")
class MovieListRouteTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun movie(id: String, title: String, director: String) = Movie(
        id = id,
        title = title,
        director = director,
        year = 2023,
        rating = Rating(8),
        review = "",
        dateWatched = LocalDate.now().minusDays(id.length.toLong())
    )

    private val dune = movie("d", "Dune: Part Two", "Denis Villeneuve")
    private val pastLives = movie("pp", "Past Lives", "Celine Song")

    private fun show(onMovieClicked: (String) -> Unit = {}): MovieListViewModel {
        val repository = FakeMovieRepository(seed = listOf(dune, pastLives))
        val viewModel =
            MovieListViewModel(GetEntriesUseCase(repository), DeleteEntryUseCase(repository))
        composeTestRule.setContent {
            val host = remember { TopBarSearchHost() }
            Column {
                SearchTopBar(title = host.title ?: "App name", spec = host.current)
                MovieListRoute(
                    viewModel = viewModel,
                    searchHost = host,
                    onMovieClicked = onMovieClicked,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        composeTestRule.waitForIdle()
        return viewModel
    }

    @Test
    fun registersMyMoviesAndTheMovieSearchLabels() {
        show()

        composeTestRule.onNodeWithText("My movies").assertExists()
        composeTestRule.onNodeWithText("App name").assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_BUTTON)
            .assertContentDescriptionEquals("Search movies")
            .performClick()
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_FIELD)
            .assertContentDescriptionEquals("Search by title or director")
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_CLOSE_BUTTON).assertExists()
    }

    @Test
    fun searchingByDirector_narrowsTheList_andCountsTheMatches() {
        show()
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_BUTTON).performClick()

        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_FIELD).performTextInput("villeneuve")

        composeTestRule.onNodeWithText("Dune: Part Two").assertExists()
        composeTestRule.onNodeWithText("Past Lives").assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieListTags.COUNT)
            .assertTextEquals("1 of 2 movies matching the search")
    }

    @Test
    fun systemBack_closesAnOpenSearch_andDoesNotLeave() {
        val viewModel = show()
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_FIELD).performTextInput("past")

        composeTestRule.runOnUiThread {
            composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        assertEquals(SearchUiState(), viewModel.searchState.value)
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithText("Dune: Part Two").assertExists()
        assertFalse(composeTestRule.activity.isFinishing)
    }

    @Test
    fun openingAMovie_closesTheSearchBeforeNavigating() {
        val searchAtClick = mutableListOf<Pair<String, SearchUiState>>()
        lateinit var viewModel: MovieListViewModel
        viewModel =
            show(onMovieClicked = { id -> searchAtClick += id to viewModel.searchState.value })
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_FIELD).performTextInput("past")

        composeTestRule.onNodeWithText("Past Lives").performClick()

        assertEquals(listOf("pp" to SearchUiState()), searchAtClick)
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_FIELD).assertDoesNotExist()
    }
}

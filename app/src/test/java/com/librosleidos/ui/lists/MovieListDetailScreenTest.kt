package com.librosleidos.ui.lists

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec shared-book-lists "Movie List Detail" and "Movies Are Copies" at screen level. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MovieListDetailScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val dune = Movie(
        "m1",
        "Dune: Part Two",
        "Denis Villeneuve",
        2024,
        Rating(9),
        "",
        LocalDate.of(2026, 1, 15)
    )

    private fun detail(
        state: ListDetailUiState<Movie>,
        onAdd: () -> Unit = {},
        onCopy: (String) -> Unit = {}
    ) = composeTestRule.setContent {
        MovieListDetailScreen(
            state = state,
            onAddMovie = onAdd,
            onMovieClicked = {},
            onRemoveMember = {},
            onCopyRequested = {},
            onCopyDismissed = {},
            onCopyMovie = onCopy
        )
    }

    @Test
    fun showsTheMovieRowActionsAndBadge() {
        var added = 0
        detail(ListDetailUiState(name = "Films", entries = listOf(dune)), onAdd = { added++ })

        composeTestRule.onNodeWithText("Dune: Part Two").assertExists()
        composeTestRule.onNodeWithText("Denis Villeneuve · 2024").assertExists()
        composeTestRule.onNodeWithTag(ListsTags.movie("m1")).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.movieRating("m1"), useUnmergedTree = true)
            .assertContentDescriptionEquals("Rating 9 of 10")
        composeTestRule.onNodeWithText("Copy from my movies").assertExists()
        composeTestRule.onNodeWithText("Invite").assertExists()
        composeTestRule.onNodeWithTag("list_detail_add_movie_button").performClick()
        assertEquals(1, added)
        composeTestRule.onNodeWithText("Add book").assertDoesNotExist()
    }

    @Test
    fun searchWithNoMatchesSaysSo() {
        detail(ListDetailUiState(name = "Films", isSearchActive = true))

        composeTestRule.onNodeWithTag(ListsTags.SEARCH_EMPTY)
            .assertTextEquals("No movies match your search.")
    }

    @Test
    fun copyDialogOffersPersonalMoviesOrSaysThereAreNone() {
        var copied: String? = null
        detail(
            ListDetailUiState(
                name = "Films",
                showCopyPicker = true,
                personalEntries = listOf(dune)
            ),
            onCopy = { copied = it }
        )

        composeTestRule.onNodeWithText("Copy a movie into this list").assertExists()
        composeTestRule.onNodeWithTag(ListsTags.copyItem("m1")).performClick()
        assertEquals("m1", copied)
    }

    @Test
    fun emptyCopyDialogSaysYouHaveNoMovies() {
        detail(ListDetailUiState<Movie>(name = "Films", showCopyPicker = true))

        composeTestRule.onNodeWithText("You have no movies to copy.").assertExists()
    }
}

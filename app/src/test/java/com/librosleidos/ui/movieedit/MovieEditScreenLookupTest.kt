package com.librosleidos.ui.movieedit

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.ui.CoilTestRule
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec movie-entry "Movie Metadata Lookup" and "Movie Entry Accessibility and Tags" (screen). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MovieEditScreenLookupTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val coilTestRule = CoilTestRule()

    private val today = LocalDate.of(2025, 3, 1)
    private val queries = mutableListOf<String>()
    private val chosen = mutableListOf<MovieMetadata>()
    private var searched = 0
    private val alien = MovieMetadata("Alien", 1979, "https://image.tmdb.org/t/p/w185/a.jpg")
    private val dune = MovieMetadata("Dune", null, null)

    private fun show(search: MovieSearchState, enabled: Boolean = true) {
        composeTestRule.setContent {
            MovieEditScreen(
                state = MovieEditUiState(
                    dateWatched = today,
                    searchEnabled = enabled,
                    search = search
                ),
                onTitleChanged = {}, onDirectorChanged = {}, onYearChanged = {},
                onDateWatchedChanged = {}, onRatingChanged = {}, onReviewChanged = {},
                onSaveRequested = {}, onCancelRequested = {},
                onSearchQueryChanged = { queries += it },
                onSearchRequested = { searched++ },
                onResultSelected = { chosen += it },
                today = today
            )
        }
    }

    @Test
    fun fieldAndButtonAreLabelledTaggedAndWired() {
        show(MovieSearchState.Idle)

        composeTestRule.onNodeWithText("Search by title").assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieEditTags.SEARCH_FIELD).performTextInput("alien")
        composeTestRule.onNodeWithTag(MovieEditTags.SEARCH_BUTTON).performClick()
        assertEquals(listOf("alien"), queries)
        assertEquals(1, searched)
        composeTestRule.onNodeWithText("Search").assertExists()
    }

    private fun assertStatus(state: MovieSearchState, text: String) {
        show(state)
        composeTestRule.onNodeWithTag(MovieEditTags.SEARCH_STATUS).assert(hasText(text))
    }

    @Test
    fun loadingShowsSearching() = assertStatus(MovieSearchState.Loading, "Searching…")

    @Test
    fun unavailableShowsTheManualEntryCopy() = assertStatus(
        MovieSearchState.Unavailable,
        "Search unavailable. You can still enter the details manually."
    )

    @Test
    fun emptyShowsNoMatchesCopy() = assertStatus(
        MovieSearchState.Results(emptyList()),
        "No matches. You can still enter the details manually."
    )

    @Test
    fun resultsExposeTagsTitleYearAndPosterAndCanBeChosen() {
        show(MovieSearchState.Results(listOf(alien, dune)))

        composeTestRule.onNodeWithTag(MovieEditTags.searchResult(0)).assert(hasText("Alien (1979)"))
        composeTestRule.onNodeWithTag(MovieEditTags.searchResult(1)).assert(hasText("Dune"))
        composeTestRule.onNodeWithTag(
            MovieEditTags.searchResult(0)
        ).performScrollTo().performClick()
        assertEquals(listOf(alien), chosen)
    }

    @Test
    fun noDirectorIsOfferedInResults() {
        show(MovieSearchState.Results(listOf(alien)))

        composeTestRule.onNodeWithTag(MovieEditTags.searchResult(0))
            .assert(hasText("Director", substring = true).not())
    }

    /** want-to-read slice 8 (spec movie-entry "Movie Status"): Want to watch keeps the lookup. */
    @Test
    fun wantToWatchAddScreenKeepsTheLookup() {
        composeTestRule.setContent {
            MovieEditScreen(
                state = MovieEditUiState(
                    dateWatched = null,
                    searchEnabled = true,
                    search = MovieSearchState.Results(listOf(alien)),
                    status = EntryStatus.WISHLIST,
                    statusEditable = true
                ),
                onTitleChanged = {}, onDirectorChanged = {}, onYearChanged = {},
                onDateWatchedChanged = {}, onRatingChanged = {}, onReviewChanged = {},
                onSaveRequested = {}, onCancelRequested = {},
                onSearchQueryChanged = { queries += it },
                onSearchRequested = { searched++ },
                onResultSelected = { chosen += it },
                today = today
            )
        }

        composeTestRule.onNodeWithTag(MovieEditTags.SEARCH_FIELD).performTextInput("alien")
        composeTestRule.onNodeWithTag(MovieEditTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(
            MovieEditTags.searchResult(0)
        ).performScrollTo().performClick()
        assertEquals(listOf("alien"), queries)
        assertEquals(1, searched)
        assertEquals(listOf(alien), chosen)
        composeTestRule.onNodeWithTag(MovieEditTags.DATE_FIELD).assertDoesNotExist()
    }

    @Test
    fun editScreenShowsNoLookupControls() {
        show(MovieSearchState.Idle, enabled = false)

        composeTestRule.onNodeWithTag(MovieEditTags.SEARCH_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.SEARCH_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Search by title").assertDoesNotExist()
    }
}

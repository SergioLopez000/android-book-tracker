package com.librosleidos.ui.movies

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.ui.CoilTestRule
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Movies-section task 8.2 (design D14, D16): the stateless movie library.
 * Spec: movie-library "List Movies", "Filter Movies by Minimum Rating",
 * "Search Movies" (no-match text), "Delete Movie Entry", "Movie Library Tags".
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MovieListScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val coilTestRule = CoilTestRule()

    private val pastLives = Movie(
        id = "m1",
        title = "Past Lives",
        director = "Celine Song",
        year = 2023,
        rating = Rating(8),
        review = "Quiet and precise.",
        dateWatched = LocalDate.of(2025, 2, 22)
    )

    private val events = mutableListOf<String>()

    private fun show(state: MovieListUiState) {
        composeTestRule.setContent {
            MovieListScreen(
                state = state,
                onSortSelected = { events += "sort:$it" },
                onMinRatingSelected = { events += "min:$it" },
                onDeleteRequested = { events += "delete:$it" },
                onDeleteConfirmed = { events += "confirm" },
                onDeleteCancelled = { events += "cancel" },
                onDateRangeSelected = { events += "range:$it" },
                onAddRequested = { events += "add" },
                onMovieClicked = { events += "open:$it" }
            )
        }
    }

    private fun loaded(vararg movies: Movie, total: Int = movies.size) = MovieListUiState(
        movies = movies.toList(),
        totalCount = total,
        isLoading = false,
        isEmpty = movies.isEmpty()
    )

    @Test
    fun row_showsTitleDirectorYearWatchedBadgeAndReview() {
        show(loaded(pastLives))

        composeTestRule.onNodeWithText("Past Lives").assertExists()
        composeTestRule.onNodeWithText("Celine Song · 2023").assertExists()
        composeTestRule.onNodeWithText("Watched 2025-02-22").assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.ratingBadge("m1"), useUnmergedTree = true)
            .assertContentDescriptionEquals("Rating 8 of 10")
        composeTestRule.onNodeWithText("Quiet and precise.").assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.COUNT).assertTextEquals("1 movie")
    }

    @Test
    fun partialSecondaryLines_showOnlyThePresentParts() {
        val noDirector = pastLives.copy(id = "a", title = "A", director = "", year = 1999)
        val noYear = pastLives.copy(id = "b", title = "B", director = "Agnès Varda", year = null)
        val neither = pastLives.copy(id = "c", title = "C", director = "", year = null)
        show(loaded(noDirector, noYear, neither))

        composeTestRule.onNodeWithText("1999").assertExists()
        composeTestRule.onNodeWithText("Agnès Varda").assertExists()
        composeTestRule.onNodeWithText(" · ", substring = true).assertDoesNotExist()
    }

    @Test
    fun unratedMovie_showsNotRated_andEmptyReviewIsOmitted() {
        show(loaded(pastLives.copy(rating = null, review = "")))

        composeTestRule.onNodeWithTag(MovieListTags.ratingBadge("m1"), useUnmergedTree = true)
            .assertContentDescriptionEquals("Not rated")
        composeTestRule.onNodeWithText("Quiet and precise.").assertDoesNotExist()
    }

    @Test
    fun emptyLibrary_showsTheEmptyMessageAndTheAddAction() {
        show(MovieListUiState(isLoading = false, isEmpty = true))

        composeTestRule.onNodeWithTag(MovieListTags.EMPTY_STATE)
            .assertTextEquals("No movies yet. Add one to get started.")
        composeTestRule.onNodeWithTag(MovieListTags.LOADING).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON)
            .assertTextEquals("Add movie")
            .performClick()
        assertEquals(listOf("add"), events)
    }

    @Test
    fun loading_showsTheSpinnerAndNoCountLine() {
        show(MovieListUiState())

        composeTestRule.onNodeWithTag(MovieListTags.LOADING).assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.COUNT).assertDoesNotExist()
    }

    @Test
    fun filterEmpty_showsTheMovieFilterMessageAndCount() {
        show(
            MovieListUiState(
                minRating = MinRatingFilter.EIGHT_PLUS,
                totalCount = 6,
                isLoading = false,
                isEmpty = true
            )
        )

        composeTestRule.onNodeWithTag(MovieListTags.FILTER_EMPTY).assertTextEquals(
            "No movies match this minimum rating. Choose All to see all your movies."
        )
        composeTestRule.onNodeWithTag(MovieListTags.EMPTY_STATE).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieListTags.COUNT)
            .assertTextEquals("0 of 6 movies rated 8+")
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
            )
    }

    @Test
    fun searchEmpty_showsTheMovieSearchMessage() {
        show(
            MovieListUiState(
                totalCount = 2,
                isLoading = false,
                isEmpty = true,
                isSearchActive = true
            )
        )

        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_EMPTY)
            .assertTextEquals("No movies match your search.")
        composeTestRule.onNodeWithTag(MovieListTags.COUNT)
            .assertTextEquals("0 of 2 movies matching the search")
    }

    @Test
    fun deleteDialog_showsTheMovieTextsAndForwardsTheActions() {
        show(loaded(pastLives).copy(pendingDeleteId = "m1"))

        composeTestRule.onNodeWithTag(MovieListTags.DELETE_DIALOG).assertExists()
        composeTestRule.onNodeWithText("Delete movie?").assertExists()
        composeTestRule.onNodeWithText(
            "Remove \"Past Lives\" from your movies? This cannot be undone."
        ).assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.DELETE_CONFIRM_BUTTON)
            .assertTextEquals("Delete")
            .performClick()
        composeTestRule.onNodeWithTag(MovieListTags.DELETE_CANCEL_BUTTON)
            .assertTextEquals("Cancel")
            .performClick()
        assertEquals(listOf("confirm", "cancel"), events)
    }

    @Test
    fun removeAndRow_forwardTheMovieId_withA48dpRemoveTarget() {
        show(loaded(pastLives))

        composeTestRule.onNodeWithTag(MovieListTags.removeButton("m1"))
            .assertTextEquals("Remove")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag(MovieListTags.item("m1")).performClick()
        assertEquals(listOf("delete:m1", "open:m1"), events)
        composeTestRule.onNodeWithTag(MovieListTags.DELETE_DIALOG).assertDoesNotExist()
    }

    @Test
    fun controls_areTaggedWithTheMoviePrefix_andForwardTheirChoice() {
        show(loaded(pastLives))

        composeTestRule.onNodeWithTag(MovieListTags.LIST).assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.sort(BookSort.DATE_FINISHED_DESC))
            .assertIsSelected()
        composeTestRule.onNodeWithTag(MovieListTags.minRating(MinRatingFilter.ALL))
            .assertIsSelected()
        composeTestRule.onNodeWithTag(MovieListTags.filter(DateRangeFilter.LAST_MONTH))
            .performClick()
        composeTestRule.onNodeWithTag(MovieListTags.sort(BookSort.RATING_DESC)).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.minRating(MinRatingFilter.FIVE_PLUS))
            .performClick()
        assertEquals(listOf("range:LAST_MONTH", "sort:RATING_DESC", "min:FIVE_PLUS"), events)
    }

    @Test
    fun dateRangeRow_isLabelledDateWatched() {
        show(loaded(pastLives))

        composeTestRule.onNodeWithContentDescription("Date watched").assertExists()
    }

    @Test
    fun tagValues_matchTheMovieLibraryTagsSpec() {
        val expected = listOf(
            MovieListTags.LIST to "movie_list",
            MovieListTags.ADD_BUTTON to "movie_list_add_button",
            MovieListTags.LOADING to "movie_list_loading",
            MovieListTags.EMPTY_STATE to "movie_list_empty_state",
            MovieListTags.FILTER_EMPTY to "movie_list_filter_empty",
            MovieListTags.COUNT to "movie_list_count",
            MovieListTags.SEARCH_BUTTON to "movie_list_search_button",
            MovieListTags.SEARCH_FIELD to "movie_list_search_field",
            MovieListTags.SEARCH_CLOSE_BUTTON to "movie_list_search_close_button",
            MovieListTags.SEARCH_EMPTY to "movie_list_search_empty",
            MovieListTags.filter(DateRangeFilter.LAST_YEAR) to "movie_list_filter_last_year",
            MovieListTags.minRating(MinRatingFilter.EIGHT_PLUS) to
                "movie_list_min_rating_eight_plus",
            MovieListTags.sort(BookSort.RATING_DESC) to "movie_list_sort_rating_desc",
            MovieListTags.item("7") to "movie_list_item_7",
            MovieListTags.removeButton("7") to "movie_list_remove_button_7",
            MovieListTags.ratingBadge("7") to "movie_list_rating_badge_7",
            MovieListTags.DELETE_DIALOG to "movie_list_delete_dialog",
            MovieListTags.DELETE_CONFIRM_BUTTON to "movie_list_delete_confirm_button",
            MovieListTags.DELETE_CANCEL_BUTTON to "movie_list_delete_cancel_button",
            MovieListTags.SEARCH.button to "movie_list_search_button",
            MovieListTags.SEARCH.field to "movie_list_search_field",
            MovieListTags.SEARCH.closeButton to "movie_list_search_close_button"
        )
        expected.forEach { (actual, want) -> assertEquals(want, actual) }
    }

    private val posterUrl = "https://image.tmdb.org/t/p/w185/abc.jpg"

    @Test
    fun row_withAnAllowedPoster_exposesItDecorativeUnderItsTag() {
        show(loaded(pastLives.copy(posterUrl = posterUrl)))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(MovieListTags.poster("m1"), useUnmergedTree = true)
            .assertExists()
        composeTestRule.onNodeWithContentDescription("Past Lives poster", useUnmergedTree = true)
            .assertDoesNotExist()
        assertEquals(1, coilTestRule.requestCount)
    }

    @Test
    fun row_withoutAPosterOrWithADisallowedOne_showsThePlaceholderAndMakesNoRequest() {
        show(
            loaded(
                pastLives,
                pastLives.copy(id = "m2", posterUrl = "https://evil.example/x.jpg"),
                pastLives.copy(id = "m3", posterUrl = "http://image.tmdb.org/x.jpg")
            )
        )
        composeTestRule.waitForIdle()

        listOf("m1", "m2", "m3").forEach {
            composeTestRule.onNodeWithTag(MovieListTags.poster(it), useUnmergedTree = true)
                .assertExists()
        }
        assertEquals(0, coilTestRule.requestCount)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp")
    fun row_withAPosterStillFitsOn320dp() {
        show(loaded(pastLives.copy(posterUrl = posterUrl)))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(MovieListTags.removeButton("m1")).assertIsDisplayed()
        composeTestRule.onNodeWithText("Quiet and precise.").assertIsDisplayed()
    }

    @Test
    fun posterTag_matchesTheSpec() {
        assertEquals("movie_list_poster_m1", MovieListTags.poster("m1"))
    }
}

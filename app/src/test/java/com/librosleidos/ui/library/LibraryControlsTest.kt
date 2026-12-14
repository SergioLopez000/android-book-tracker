package com.librosleidos.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.ui.list.BookListTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Slice 7 task 7.1 (movies-section design D14). The shared library controls
 * driven by a movie copy and the `movie_list` tag prefix. Spec: movie-library
 * "Filter Movies by Minimum Rating" (count line, filter-empty), "Search
 * Movies" (search-empty), "Filter Movies by Date Range" (group label),
 * "Movie Library Tags". S2, S7.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LibraryControlsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val copy = LibraryCopy(
        singular = "movie",
        plural = "movies",
        emptyLibrary = "No movies yet. Add one to get started.",
        filterEmpty = "No movies match this minimum rating. Choose All to see all your movies.",
        searchEmpty = "No movies match your search.",
        dateGroupLabel = "Date watched"
    )
    private val tags = LibraryTags("movie_list")

    private fun countLine(shown: Int, total: Int, min: MinRatingFilter, searching: Boolean) {
        composeTestRule.setContent {
            CountLine(
                shown = shown,
                total = total,
                minRating = min,
                isSearchActive = searching,
                copy = copy,
                tags = tags
            )
        }
    }

    @Test
    fun countLine_withAll_readsMMoviesAsAPoliteLiveRegion() {
        countLine(shown = 6, total = 6, min = MinRatingFilter.ALL, searching = false)

        composeTestRule.onNodeWithTag("movie_list_count")
            .assertTextEquals("6 movies")
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
            )
    }

    @Test
    fun countLine_withOneMovie_usesTheSingular() {
        countLine(shown = 1, total = 1, min = MinRatingFilter.ALL, searching = false)

        composeTestRule.onNodeWithTag("movie_list_count").assertTextEquals("1 movie")
    }

    @Test
    fun countLine_withEightPlus_readsNOfMMoviesRated() {
        countLine(shown = 2, total = 6, min = MinRatingFilter.EIGHT_PLUS, searching = false)

        composeTestRule.onNodeWithTag("movie_list_count").assertTextEquals("2 of 6 movies rated 8+")
    }

    @Test
    fun countLine_searchingWithAll_readsMatchingTheSearch() {
        countLine(shown = 2, total = 6, min = MinRatingFilter.ALL, searching = true)

        composeTestRule.onNodeWithTag("movie_list_count")
            .assertTextEquals("2 of 6 movies matching the search")
    }

    @Test
    fun countLine_searchingWithFivePlus_readsRatedAndMatching() {
        countLine(shown = 1, total = 6, min = MinRatingFilter.FIVE_PLUS, searching = true)

        composeTestRule.onNodeWithTag("movie_list_count")
            .assertTextEquals("1 of 6 movies rated 5+ matching the search")
    }

    private fun message(
        isLoading: Boolean = false,
        isEmpty: Boolean = true,
        searching: Boolean = false,
        min: MinRatingFilter = MinRatingFilter.ALL
    ) {
        composeTestRule.setContent {
            LazyColumn {
                libraryBody(
                    isLoading = isLoading,
                    isEmpty = isEmpty,
                    isSearchActive = searching,
                    minRating = min,
                    copy = copy,
                    tags = tags
                ) { item { Text("the list") } }
            }
        }
    }

    @Test
    fun message_searchEmpty_winsOverFilterEmptyAndEmpty() {
        message(searching = true, min = MinRatingFilter.EIGHT_PLUS)

        composeTestRule.onNodeWithTag("movie_list_search_empty")
            .assertTextEquals("No movies match your search.")
        composeTestRule.onNodeWithTag("movie_list_filter_empty").assertDoesNotExist()
        composeTestRule.onNodeWithTag("movie_list_empty_state").assertDoesNotExist()
    }

    @Test
    fun message_filterEmpty_winsOverEmptyWhenNotSearching() {
        message(min = MinRatingFilter.FIVE_PLUS)

        composeTestRule.onNodeWithTag("movie_list_filter_empty").assertTextEquals(copy.filterEmpty)
        composeTestRule.onNodeWithTag("movie_list_empty_state").assertDoesNotExist()
    }

    @Test
    fun message_emptyWithAll_showsTheEmptyLibrary() {
        message()

        composeTestRule.onNodeWithTag("movie_list_empty_state")
            .assertTextEquals("No movies yet. Add one to get started.")
        composeTestRule.onNodeWithText("the list").assertDoesNotExist()
    }

    @Test
    fun message_loading_winsOverEverything() {
        message(isLoading = true, searching = true)

        composeTestRule.onNodeWithTag("movie_list_loading").assertExists()
        composeTestRule.onNodeWithTag("movie_list_search_empty").assertDoesNotExist()
    }

    @Test
    fun message_notEmpty_showsTheListSlot() {
        message(isEmpty = false, searching = true, min = MinRatingFilter.EIGHT_PLUS)

        composeTestRule.onNodeWithText("the list").assertExists()
        composeTestRule.onNodeWithTag("movie_list_search_empty").assertDoesNotExist()
    }

    @Test
    fun chips_carryTheMovieTags_selectionAndCallbacks() {
        val sorts = mutableListOf<BookSort>()
        val minimums = mutableListOf<MinRatingFilter>()
        composeTestRule.setContent {
            Column {
                SortChips(
                    selected = BookSort.RATING_DESC,
                    onSelected = { sorts += it },
                    tags = tags
                )
                MinRatingChips(
                    selected = MinRatingFilter.ALL,
                    onSelected = { minimums += it },
                    tags = tags
                )
            }
        }

        composeTestRule.onNodeWithTag("movie_list_sort_rating_desc").assertIsSelected()
        composeTestRule.onNodeWithTag("movie_list_sort_date_finished_desc")
            .assertIsNotSelected()
            .performClick()
        composeTestRule.onNodeWithTag("movie_list_min_rating_all").assertIsSelected()
        composeTestRule.onNodeWithTag("movie_list_min_rating_five_plus").assertIsNotSelected()
        composeTestRule.onNodeWithTag("movie_list_min_rating_eight_plus").performClick()

        assertEquals(listOf(BookSort.DATE_FINISHED_DESC), sorts)
        assertEquals(listOf(MinRatingFilter.EIGHT_PLUS), minimums)
    }

    @Test
    fun dateRow_carriesTheMovieTagsAndTheDateWatchedGroupLabel() {
        val ranges = mutableListOf<DateRangeFilter>()
        composeTestRule.setContent {
            DateRangeRow(
                selected = DateRangeFilter.ALL_TIME,
                onSelected = { ranges += it },
                copy = copy,
                tags = tags
            )
        }

        composeTestRule.onNodeWithContentDescription("Date watched").assertExists()
        composeTestRule.onNodeWithTag("movie_list_filter_all_time").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("movie_list_filter_last_year").assertIsEnabled()
        composeTestRule.onNodeWithTag("movie_list_filter_last_month").performClick()

        assertEquals(listOf(DateRangeFilter.LAST_MONTH), ranges)
    }

    @Test
    fun dateRow_withoutAGroupLabel_addsNoLabel() {
        composeTestRule.setContent {
            DateRangeRow(
                selected = DateRangeFilter.ALL_TIME,
                onSelected = {},
                copy = copy.copy(dateGroupLabel = null),
                tags = tags
            )
        }

        composeTestRule.onNodeWithContentDescription("Date watched").assertDoesNotExist()
        composeTestRule.onNodeWithTag("movie_list_filter_all_time").assertExists()
    }

    @Test
    fun bookPrefix_buildsExactlyTheBookListTags() {
        val book = LibraryTags("book_list")

        assertEquals(
            listOf(
                BookListTags.LIST, BookListTags.ADD_BUTTON, BookListTags.LOADING,
                BookListTags.EMPTY_STATE, BookListTags.FILTER_EMPTY, BookListTags.COUNT,
                BookListTags.SEARCH_EMPTY, BookListTags.SEARCH,
                BookListTags.DELETE_DIALOG, BookListTags.DELETE_CONFIRM_BUTTON,
                BookListTags.DELETE_CANCEL_BUTTON
            ),
            listOf(
                book.list, book.addButton, book.loading, book.emptyState, book.filterEmpty,
                book.count, book.searchEmpty, book.search, book.deleteDialog,
                book.deleteConfirmButton, book.deleteCancelButton
            )
        )
        DateRangeFilter.entries.forEach { assertEquals(BookListTags.filter(it), book.filter(it)) }
        MinRatingFilter.entries.forEach {
            assertEquals(BookListTags.minRating(it), book.minRating(it))
        }
        BookSort.entries.forEach { assertEquals(BookListTags.sort(it), book.sort(it)) }
        assertEquals(BookListTags.item("x-1"), book.item("x-1"))
        assertEquals(BookListTags.removeButton("x-1"), book.removeButton("x-1"))
        assertEquals(BookListTags.ratingBadge("x-1"), book.ratingBadge("x-1"))
    }
}

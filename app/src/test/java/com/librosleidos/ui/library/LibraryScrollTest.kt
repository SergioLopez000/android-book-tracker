package com.librosleidos.ui.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.ui.list.BookListScreen
import com.librosleidos.ui.list.BookListTags
import com.librosleidos.ui.list.BookListUiState
import com.librosleidos.ui.movies.MovieListScreen
import com.librosleidos.ui.movies.MovieListTags
import com.librosleidos.ui.movies.MovieListUiState
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * S8: the add action, controls and count line are the header of the list, so
 * they scroll away with it and a small phone still shows the rows.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp")
class LibraryScrollTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val books = (1..30).map {
        Book("b$it", "Book $it", "Author", null, null, "", LocalDate.of(2026, 1, 15))
    }
    private val movies = (1..30).map {
        Movie("m$it", "Movie $it", "", null, null, "", LocalDate.of(2026, 1, 15))
    }

    @Test
    fun books_controlsScrollAwayWithTheList() {
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(books = books, totalCount = 30, isLoading = false),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithText("Book 1").assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.LIST).performScrollToIndex(20)
        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).assertIsNotDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.COUNT).assertIsNotDisplayed()
    }

    @Test
    fun movies_controlsScrollAwayWithTheList() {
        composeTestRule.setContent {
            MovieListScreen(
                state = MovieListUiState(movies = movies, totalCount = 30, isLoading = false),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithText("Movie 1").assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.LIST).performScrollToIndex(20)
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).assertIsNotDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.COUNT).assertIsNotDisplayed()
    }

    /** want-to-read D10: the tabs are fixed above the scrolling list. */
    @Test
    fun books_readTab_tabsControlsAndFirstRowVisible_andTheTabsStayWhileScrolling() {
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(books = books, totalCount = 30, isLoading = false),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.filter(DateRangeFilter.ALL_TIME))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.sort(BookSort.RATING_DESC)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.minRating(MinRatingFilter.EIGHT_PLUS))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.COUNT).assertIsDisplayed()
        composeTestRule.onNodeWithText("Book 1").assertIsDisplayed()

        composeTestRule.onNodeWithTag(BookListTags.LIST).performScrollToIndex(20)
        composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).assertIsNotDisplayed()
    }

    @Test
    fun books_wishlistTab_tabsAddCountAndFirstRowVisible() {
        val wishlist = (1..30).map {
            Book(
                id = "w$it",
                title = "Wish $it",
                author = "Author",
                coverUrl = null,
                rating = null,
                review = "",
                dateFinished = null,
                status = EntryStatus.WISHLIST
            )
        }
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(
                    books = wishlist,
                    totalCount = 30,
                    isLoading = false,
                    status = EntryStatus.WISHLIST
                ),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.COUNT).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.markFinishedButton("w1")).assertIsDisplayed()
    }

    /** want-to-read D10, task 6.1: the movie tabs are fixed above the scrolling list. */
    @Test
    fun movies_watchedTab_tabsControlsAndFirstRowVisible_andTheTabsStayWhileScrolling() {
        composeTestRule.setContent {
            MovieListScreen(
                state = MovieListUiState(movies = movies, totalCount = 30, isLoading = false),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.filter(DateRangeFilter.ALL_TIME))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.sort(BookSort.RATING_DESC)).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.minRating(MinRatingFilter.EIGHT_PLUS))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.COUNT).assertIsDisplayed()
        composeTestRule.onNodeWithText("Movie 1").assertIsDisplayed()

        composeTestRule.onNodeWithTag(MovieListTags.LIST).performScrollToIndex(20)
        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).assertIsNotDisplayed()
    }

    @Test
    fun movies_wishlistTab_tabsAddCountAndFirstRowVisible() {
        val wishlist = (1..30).map {
            Movie(
                id = "w$it",
                title = "Wish $it",
                director = "",
                year = null,
                rating = null,
                review = "",
                dateWatched = null,
                status = EntryStatus.WISHLIST
            )
        }
        composeTestRule.setContent {
            MovieListScreen(
                state = MovieListUiState(
                    movies = wishlist,
                    totalCount = 30,
                    isLoading = false,
                    status = EntryStatus.WISHLIST
                ),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.COUNT).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.markFinishedButton("w1")).assertIsDisplayed()
    }

    @Test
    fun emptyMessage_staysVisibleWithTheControls() {
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(isLoading = false, isEmpty = true),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.EMPTY_STATE).assertIsDisplayed()
    }
}

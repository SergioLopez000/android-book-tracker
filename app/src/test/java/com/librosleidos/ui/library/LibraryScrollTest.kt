package com.librosleidos.ui.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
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

package com.librosleidos

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.ui.list.BookListTags
import com.librosleidos.ui.movies.MovieListTags
import com.librosleidos.ui.navigation.Section
import com.librosleidos.ui.stats.StatsTags
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Reading-stats slice 5 (tasks 5.1-5.3): the statistics icon on Books and Movies opens the
 * section's statistics; Back returns to the library. Specs library-statistics "Statistics
 * Top-Bar Action", "Separate Book and Movie Statistics", "Statistics Navigation",
 * section-navigation "Bottom Navigation Bar", "Section Titles".
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w411dp-h891dp")
class StatsWiringSmokeTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<SmokeTestApp>()

    private fun book(id: String, year: Int) =
        Book(id, "Book $id", "A", null, null, "", LocalDate.of(year, 3, 1))

    private fun movie(id: String, year: Int) =
        Movie(id, "Movie $id", "", null, null, "", LocalDate.of(year, 3, 1))

    private fun seed() = runBlocking {
        app.books.save(book("b1", 2024))
        app.books.save(book("b2", 2024))
        app.books.save(book("b3", 2023))
        app.movies.save(movie("m1", 2024))
    }

    private fun waitForTag(tag: String) = composeTestRule.waitUntil(timeoutMillis = 5_000) {
        composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForCount(tag: String) = composeTestRule.waitUntil(timeoutMillis = 5_000) {
        composeTestRule.onAllNodesWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }

    private fun back() {
        composeTestRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun booksIcon_opensBookStatistics_andSystemBackReturnsToBooks() {
        seed()
        waitForTag(BookListTags.STATS_BUTTON)
        composeTestRule.onNodeWithContentDescription("Show book statistics").assertExists()
        composeTestRule.onNodeWithTag(BookListTags.STATS_BUTTON).performClick()
        waitForCount(StatsTags.BOOKS.count(2024))

        composeTestRule.onNodeWithText("Book statistics").assertExists()
        composeTestRule.onNodeWithTag(
            StatsTags.BOOKS.count(2024),
            useUnmergedTree = true
        ).assertTextContains("2")
        composeTestRule.onNodeWithTag(
            StatsTags.BOOKS.count(2023),
            useUnmergedTree = true
        ).assertTextContains("1")
        composeTestRule.onNodeWithTag(Section.BOOKS.tag).assertDoesNotExist()

        back()
        composeTestRule.onNodeWithText("My books").assertExists()
        composeTestRule.onNodeWithTag(Section.BOOKS.tag).assertIsSelected()
    }

    @Test
    fun moviesIcon_opensMovieStatisticsApartFromBooks_andBackButtonReturns() {
        seed()
        composeTestRule.onNodeWithTag(Section.MOVIES.tag).performClick()
        waitForTag(MovieListTags.STATS_BUTTON)
        composeTestRule.onNodeWithContentDescription("Show movie statistics").assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.STATS_BUTTON).performClick()
        waitForCount(StatsTags.MOVIES.count(2024))

        composeTestRule.onNodeWithText("Movie statistics").assertExists()
        composeTestRule.onNodeWithTag(
            StatsTags.MOVIES.count(2024),
            useUnmergedTree = true
        ).assertTextContains("1")
        composeTestRule.onNodeWithTag(
            StatsTags.MOVIES.count(2023),
            useUnmergedTree = true
        ).assertDoesNotExist()
        composeTestRule.onNodeWithTag(Section.MOVIES.tag).assertDoesNotExist()

        composeTestRule.onNodeWithTag(StatsTags.MOVIES.backButton).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("My movies").assertExists()
        composeTestRule.onNodeWithTag(Section.MOVIES.tag).assertIsSelected()
    }

    @Test
    fun statisticsIgnoreTheFilter_andBackKeepsIt() {
        seed()
        composeTestRule.onNodeWithTag(BookListTags.minRating(MinRatingFilter.EIGHT_PLUS))
            .performClick()
        composeTestRule.onNodeWithTag(BookListTags.STATS_BUTTON).performClick()
        waitForCount(StatsTags.BOOKS.count(2024))
        composeTestRule.onNodeWithTag(
            StatsTags.BOOKS.count(2024),
            useUnmergedTree = true
        ).assertTextContains("2")
        composeTestRule.onNodeWithTag(
            StatsTags.BOOKS.count(2023),
            useUnmergedTree = true
        ).assertTextContains("1")

        back()
        composeTestRule.onNodeWithTag(BookListTags.minRating(MinRatingFilter.EIGHT_PLUS))
            .assertIsSelected()
    }

    @Test
    fun theIconIsHiddenWhileTheSearchIsOpen() {
        waitForTag(BookListTags.STATS_BUTTON)
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(BookListTags.STATS_BUTTON).assertDoesNotExist()
    }

    @Test
    fun anEmptySectionStillShowsTheIconAndTheEmptyMessage() {
        waitForTag(BookListTags.STATS_BUTTON)
        composeTestRule.onNodeWithTag(BookListTags.STATS_BUTTON).performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText(
                "No books to count yet. Add one to see your statistics."
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag(StatsTags.BOOKS.emptyState).assertExists()
    }
}

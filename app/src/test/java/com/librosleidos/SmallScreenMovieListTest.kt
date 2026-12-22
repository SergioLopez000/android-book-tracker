package com.librosleidos

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.ui.movies.MovieListTags
import com.librosleidos.ui.navigation.Section
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * want-to-read D10 for movies on the CI e2e emulator's screen (320x640 px at
 * mdpi, so 320x640 dp) inside the whole app (top bar, account row, bottom
 * bar), the movie twin of [SmallScreenBookListTest]: the tabs, the controls
 * and the whole title of the first movie must be above the bottom bar right
 * after a movie is added, as the e2e flows wait for the title without
 * scrolling. Spec: movie-library "Movie Library Tabs" (320x640).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w320dp-h640dp-mdpi")
class SmallScreenMovieListTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun watchedTab_firstMovieTitleIsOnScreenWithTheTabsAndControls() {
        val app = ApplicationProvider.getApplicationContext<SmokeTestApp>()
        runBlocking {
            app.movies.save(
                Movie(
                    id = "kettle",
                    title = "The Clockwork Kettle",
                    director = "A. N. Example",
                    year = 2024,
                    rating = Rating(7),
                    review = "Entirely fictional test note.",
                    dateWatched = LocalDate.now()
                )
            )
        }
        composeTestRule.onNodeWithTag(Section.MOVIES.tag).performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("The Clockwork Kettle", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.COUNT).assertIsDisplayed()
        val title = composeTestRule.onNodeWithText("The Clockwork Kettle", useUnmergedTree = true)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val bar = composeTestRule.onNodeWithTag(Section.MOVIES.tag).getUnclippedBoundsInRoot()
        assertTrue("the whole title $title is above the bottom bar $bar", title.bottom <= bar.top)
    }
}

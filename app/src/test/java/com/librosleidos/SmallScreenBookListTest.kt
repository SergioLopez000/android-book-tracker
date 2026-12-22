package com.librosleidos

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.Rating
import com.librosleidos.ui.list.BookListTags
import com.librosleidos.ui.navigation.Section
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * want-to-read D10 on the CI e2e emulator's screen (320x640 px at mdpi, so
 * 320x640 dp) inside the whole app (top bar, account row, bottom bar): the
 * tabs, the controls and the first book's title must all be on screen right
 * after a book is added, as the e2e flows wait for the title without
 * scrolling (PR #246 run 50846709738), so the whole title must be above the
 * bottom bar, not just a sliver of it. Spec: book-library "Library Tabs"
 * (Small phone).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w320dp-h640dp-mdpi")
class SmallScreenBookListTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun readTab_firstBookTitleIsOnScreenWithTheTabsAndControls() {
        val app = ApplicationProvider.getApplicationContext<SmokeTestApp>()
        runBlocking {
            app.books.save(
                Book(
                    id = "teapot",
                    title = "The Clockwork Teapot",
                    author = "A. N. Example",
                    coverUrl = null,
                    rating = Rating(7),
                    review = "Entirely fictional test note.",
                    dateFinished = LocalDate.now()
                )
            )
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("The Clockwork Teapot", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BookListTags.COUNT).assertIsDisplayed()
        val title = composeTestRule.onNodeWithText("The Clockwork Teapot", useUnmergedTree = true)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val bar = composeTestRule.onNodeWithTag(Section.BOOKS.tag).getUnclippedBoundsInRoot()
        assertTrue("the whole title $title is above the bottom bar $bar", title.bottom <= bar.top)
    }
}

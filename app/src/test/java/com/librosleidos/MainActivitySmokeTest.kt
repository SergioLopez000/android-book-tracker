package com.librosleidos

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.ui.account.DeleteAccountMessages
import com.librosleidos.ui.account.DeleteAccountTags
import com.librosleidos.ui.auth.SignInTags
import com.librosleidos.ui.list.BookListTags
import com.librosleidos.ui.lists.ListsTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Task 7.3 (design: "Wiring & Integration") — runtime-harness smoke test
 * proving the full dependency graph assembles without crashing. Launching
 * [MainActivity] exercises [com.librosleidos.di.AppContainer] construction
 * end to end (in-memory book store,
 * [com.librosleidos.data.remote.HttpUrlConnectionClient],
 * [com.librosleidos.data.remote.ChainedMetadataSource], all 5 use cases,
 * both `ViewModelProvider.Factory`s) — if `AppContainer` threw on
 * construction, `onCreate` would crash and this test would fail immediately
 * rather than time out. It then renders the list screen's empty-state
 * message on a fresh, empty store (task 7.3: "app launches to list
 * screen, empty-state shown on fresh DB").
 *
 * The app class is [SmokeTestApp] (design D9): auth is a fake in-memory
 * gateway that starts signed in, so the gate lets the list screen through
 * without Firebase; the book store is in memory.
 *
 * [androidx.compose.ui.test.junit4.createAndroidComposeRule] launches
 * [MainActivity] via a real Robolectric activity lifecycle (same harness
 * proven since Task 0's spike). [waitUntil] gives the first emission
 * of the book flow time to reach the screen before asserting.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = SmokeTestApp::class)
class MainActivitySmokeTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunches_assemblesDependencyGraphAndShowsEmptyState() {
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithText("No books yet. Add one to get started.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeTestRule.onNodeWithText("No books yet. Add one to get started.").assertExists()
    }

    /**
     * Task 2.1.2 (design D5). Spec: book-search "Top-Bar Search Field" (Open the
     * search, Other screens unchanged). My books shows the app title and the
     * magnifier; the edit screen and the shared lists screen show the title
     * only; coming back to My books brings the magnifier back, so the leaving
     * screen did not clear it.
     */
    @Test
    fun topBar_showsTheMagnifierOnMyBooksOnly() {
        val appTitle = composeTestRule.activity.getString(R.string.app_name)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag(BookListTags.SEARCH_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(appTitle).assertExists()
        composeTestRule.onNodeWithContentDescription("Search books").assertExists()

        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(appTitle).assertExists()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()

        composeTestRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Search books").assertExists()

        composeTestRule.onNodeWithTag(ListsTags.OPEN_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(appTitle).assertExists()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()
    }

    /**
     * Spec: book-search "Top-Bar Search Field" (Open the search, System Back
     * closes the search) through the real activity bar.
     */
    @Test
    fun myBooks_magnifierOpensTheField_andBackClosesItWithoutLeaving() {
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag(BookListTags.SEARCH_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).performTextInput("zzz")
        composeTestRule.onNodeWithText("No books match your search.").assertExists()

        composeTestRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).assertExists()
        composeTestRule.onNodeWithText("No books yet. Add one to get started.").assertExists()
        assert(!composeTestRule.activity.isFinishing) { "Back must not leave the screen" }
    }

    /**
     * Task 3.2.1 (design D5, D10). Spec shared-book-lists "Search a List's Books" and book-search
     * "Top-Bar Search Field" (Other screens unchanged, System Back closes the search): among the lists
     * screens only the list detail shows the magnifier; Back closes its search without leaving, and the
     * lists overview and My books keep their own bars.
     */
    @Test
    fun topBar_showsTheListSearchOnTheListDetailOnly() {
        val dispatcher = composeTestRule.activity.onBackPressedDispatcher
        fun back() {
            composeTestRule.activityRule.scenario.onActivity { dispatcher.onBackPressed() }
            composeTestRule.waitForIdle()
        }
        composeTestRule.onNodeWithTag(ListsTags.OPEN_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_BUTTON).performClick()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_NAME_FIELD).performTextInput("Club")
        composeTestRule.onNodeWithTag(ListsTags.CREATE_CONFIRM_BUTTON).performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Club").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Club").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ListsTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_FIELD).performTextInput("zzz")
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_EMPTY).assertExists()
        back()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_BUTTON).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.ADD_BOOK_BUTTON).assertExists()

        back()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_BUTTON).assertExists()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()
        back()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_BUTTON).assertDoesNotExist()
    }

    @Test
    fun deletingTheAccountFromTheEntryPointReturnsToSignIn() {
        composeTestRule.onNodeWithTag(DeleteAccountTags.ENTRY_BUTTON).performClick()
        composeTestRule.onNodeWithTag(DeleteAccountTags.CONFIRMATION_FIELD)
            .performTextInput(DeleteAccountMessages.CONFIRM_WORD)
        composeTestRule.onNodeWithTag(DeleteAccountTags.CONFIRM_BUTTON).performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag(SignInTags.SCREEN).fetchSemanticsNodes().isNotEmpty()
        }
    }
}

package com.librosleidos

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.ui.account.DeleteAccountMessages
import com.librosleidos.ui.account.DeleteAccountTags
import com.librosleidos.ui.auth.SignInTags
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

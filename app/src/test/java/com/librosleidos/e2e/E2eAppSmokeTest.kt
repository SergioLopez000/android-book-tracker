package com.librosleidos.e2e

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.E2eApp
import com.librosleidos.MainActivity
import com.librosleidos.ui.auth.SignInTags
import com.librosleidos.ui.list.BookListTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Spec e2e-testing: Offline signed-in start. The real [E2eApp] wiring, with no
 * Firebase and no network, lands on the library screen and never on sign-in.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = E2eApp::class, qualifiers = "w411dp-h891dp")
class E2eAppSmokeTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun e2eApp_startsSignedInOnTheEmptyLibrary() {
        rule.waitUntil(5_000) {
            rule.onAllNodesWithTag(BookListTags.EMPTY_STATE).fetchSemanticsNodes().isNotEmpty()
        }

        rule.onNodeWithTag(BookListTags.EMPTY_STATE).assertExists()
        rule.onNodeWithTag(SignInTags.SCREEN).assertDoesNotExist()
    }
}

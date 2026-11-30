package com.librosleidos.ui.account

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.MainActivity
import com.librosleidos.SmokeTestApp
import com.librosleidos.ui.auth.SignInTags
import com.librosleidos.ui.list.BookListTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Spec user-auth "Sign-Out Clears Local Cache" (Sign-out): the list screen's
 * sign-out action returns to the sign-in screen.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = SmokeTestApp::class)
class SignOutFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun AndroidComposeTestRule<*, *>.awaitTag(tag: String) = waitUntil(5_000) {
        onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `signing out from the list returns to the sign-in screen`() {
        rule.awaitTag(SignOutTags.BUTTON)

        rule.onNodeWithTag(SignOutTags.BUTTON).performClick()

        rule.awaitTag(SignInTags.SCREEN)
        rule.onNodeWithTag(BookListTags.ADD_BUTTON).assertDoesNotExist()
    }
}

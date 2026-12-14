package com.librosleidos.ui.auth

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.MainActivity
import com.librosleidos.SmokeTestApp
import com.librosleidos.ui.list.BookListTags
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Spec user-auth: Sign-In Required, State change drives navigation (design
 * D9). Runs the real [MainActivity] under [SmokeTestApp], whose auth is a
 * controllable in-memory gateway that starts signed in.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w411dp-h891dp")
class AuthGateTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val app: SmokeTestApp
        get() = ApplicationProvider.getApplicationContext()

    private fun AndroidComposeTestRule<*, *>.awaitTag(tag: String) = waitUntil(5_000) {
        onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun signedIn_showsTheBookListAndNotTheSignInScreen() {
        rule.awaitTag(BookListTags.EMPTY_STATE)

        rule.onNodeWithTag(BookListTags.EMPTY_STATE).assertExists()
        rule.onNodeWithTag(SignInTags.SCREEN).assertDoesNotExist()
    }

    @Test
    fun flipToSignedOut_returnsToTheSignInScreen() {
        rule.awaitTag(BookListTags.EMPTY_STATE)

        runBlocking { app.authGateway.signOut() }

        rule.awaitTag(SignInTags.SCREEN)
        rule.onNodeWithTag(SignInTags.SCREEN).assertExists()
        rule.onNodeWithTag(BookListTags.EMPTY_STATE).assertDoesNotExist()
        rule.onNodeWithTag(BookListTags.ADD_BUTTON).assertDoesNotExist()
    }

    @Test
    fun signInAgainAfterSignOut_showsTheBookListAgain() {
        rule.awaitTag(BookListTags.EMPTY_STATE)
        runBlocking { app.authGateway.signOut() }
        rule.awaitTag(SignInTags.SCREEN)

        app.authGateway.signInAs("another-user")

        rule.awaitTag(BookListTags.EMPTY_STATE)
        rule.onNodeWithTag(SignInTags.SCREEN).assertDoesNotExist()
    }
}

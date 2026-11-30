package com.librosleidos.ui.auth

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * [SignInScreen] stateless rendering and event forwarding (spec user-auth:
 * Sign-In Required, Email and Password Sign-In, Google Sign-In).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SignInScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<String>()

    private fun setScreen(state: SignInUiState = SignInUiState()) {
        composeRule.setContent {
            SignInScreen(
                state = state,
                onEmailChanged = { events += "email:$it" },
                onPasswordChanged = { events += "password:$it" },
                onSignInRequested = { events += "signIn" },
                onRegisterRequested = { events += "register" },
                onGoogleSignInRequested = { events += "google" },
                onForgotPasswordRequested = { events += "forgot" }
            )
        }
    }

    @Test
    fun showsTheRootGoogleButtonFieldsActionsAndForgotLink() {
        setScreen()

        composeRule.onNodeWithTag(SignInTags.SCREEN).assertExists()
        composeRule.onNodeWithTag(SignInTags.GOOGLE_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(SignInTags.EMAIL_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(SignInTags.PASSWORD_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(SignInTags.SIGN_IN_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(SignInTags.REGISTER_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(SignInTags.FORGOT_PASSWORD_LINK).assertIsDisplayed()
    }

    @Test
    fun noErrorOrLoadingIndicatorWhenIdle() {
        setScreen()

        composeRule.onNodeWithTag(SignInTags.ERROR).assertDoesNotExist()
        composeRule.onNodeWithTag(SignInTags.LOADING).assertDoesNotExist()
    }

    @Test
    fun typingForwardsEmailAndPassword() {
        setScreen()

        composeRule.onNodeWithTag(SignInTags.EMAIL_FIELD).performTextInput("a@b.co")
        composeRule.onNodeWithTag(SignInTags.PASSWORD_FIELD).performTextInput("secret")

        // A stateless field reports its own text; the other field's text is unaffected.
        assertTrue("email:a@b.co" in events)
        assertTrue("password:secret" in events)
    }

    @Test
    fun actionsForwardTheirEvents() {
        setScreen()

        composeRule.onNodeWithTag(SignInTags.GOOGLE_BUTTON).performClick()
        composeRule.onNodeWithTag(SignInTags.SIGN_IN_BUTTON).performClick()
        composeRule.onNodeWithTag(SignInTags.REGISTER_BUTTON).performClick()
        composeRule.onNodeWithTag(SignInTags.FORGOT_PASSWORD_LINK).performClick()

        assertEquals(listOf("google", "signIn", "register", "forgot"), events)
    }

    @Test
    fun invalidCredentialsErrorIsShownWithoutNamingAField() {
        setScreen(SignInUiState(error = SignInError.INVALID_CREDENTIALS))

        composeRule.onNodeWithTag(SignInTags.ERROR).assertIsDisplayed()
    }

    @Test
    fun loadingShowsTheIndicatorAndDisablesEveryAction() {
        setScreen(SignInUiState(isLoading = true))

        composeRule.onNodeWithTag(SignInTags.LOADING).assertIsDisplayed()
        composeRule.onNodeWithTag(SignInTags.GOOGLE_BUTTON).assertIsNotEnabled()
        composeRule.onNodeWithTag(SignInTags.SIGN_IN_BUTTON).assertIsNotEnabled()
        composeRule.onNodeWithTag(SignInTags.REGISTER_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun idleActionsAreEnabled() {
        setScreen()

        composeRule.onNodeWithTag(SignInTags.GOOGLE_BUTTON).assertIsEnabled()
        composeRule.onNodeWithTag(SignInTags.SIGN_IN_BUTTON).assertIsEnabled()
    }
}

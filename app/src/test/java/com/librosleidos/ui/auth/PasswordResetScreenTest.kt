package com.librosleidos.ui.auth

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** [PasswordResetScreen] (spec user-auth: Password Reset; design P6 neutral confirmation). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PasswordResetScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<String>()

    private fun setScreen(state: PasswordResetUiState = PasswordResetUiState()) {
        composeRule.setContent {
            PasswordResetScreen(
                state = state,
                onEmailChanged = { events += "email:$it" },
                onSendRequested = { events += "send" },
                onBackRequested = { events += "back" }
            )
        }
    }

    @Test
    fun showsTheRootFieldSendAndBack() {
        setScreen()

        composeRule.onNodeWithTag(PasswordResetTags.SCREEN).assertExists()
        composeRule.onNodeWithTag(PasswordResetTags.EMAIL_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(PasswordResetTags.SEND_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(PasswordResetTags.BACK_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(PasswordResetTags.CONFIRMATION).assertDoesNotExist()
        composeRule.onNodeWithTag(PasswordResetTags.ERROR).assertDoesNotExist()
    }

    @Test
    fun typingSendingAndGoingBackForwardEvents() {
        setScreen()

        composeRule.onNodeWithTag(PasswordResetTags.EMAIL_FIELD).performTextInput("a@b.co")
        composeRule.onNodeWithTag(PasswordResetTags.SEND_BUTTON).performClick()
        composeRule.onNodeWithTag(PasswordResetTags.BACK_BUTTON).performClick()

        assertEquals(listOf("email:a@b.co", "send", "back"), events)
    }

    @Test
    fun sentShowsTheNeutralConfirmationAndNoError() {
        setScreen(PasswordResetUiState(status = PasswordResetStatus.SENT))

        composeRule.onNodeWithTag(PasswordResetTags.CONFIRMATION).assertIsDisplayed()
        composeRule.onNodeWithTag(PasswordResetTags.ERROR).assertDoesNotExist()
    }

    private fun assertShowsOnlyTheError(status: PasswordResetStatus) {
        setScreen(PasswordResetUiState(status = status))

        composeRule.onNodeWithTag(PasswordResetTags.ERROR).assertIsDisplayed()
        composeRule.onNodeWithTag(PasswordResetTags.CONFIRMATION).assertDoesNotExist()
    }

    @Test
    fun invalidEmailShowsTheErrorAndNoConfirmation() =
        assertShowsOnlyTheError(PasswordResetStatus.INVALID_EMAIL)

    @Test
    fun networkFailureShowsTheErrorAndNoConfirmation() =
        assertShowsOnlyTheError(PasswordResetStatus.NETWORK)

    @Test
    fun otherFailureShowsTheErrorAndNoConfirmation() =
        assertShowsOnlyTheError(PasswordResetStatus.FAILED)

    @Test
    fun loadingShowsTheIndicatorAndDisablesSend() {
        setScreen(PasswordResetUiState(isLoading = true))

        composeRule.onNodeWithTag(PasswordResetTags.LOADING).assertIsDisplayed()
        composeRule.onNodeWithTag(PasswordResetTags.SEND_BUTTON).assertIsNotEnabled()
    }
}

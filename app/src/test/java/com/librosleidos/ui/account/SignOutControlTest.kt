package com.librosleidos.ui.account

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** [SignOutControl]: the list screen's sign-out action and its unsynced-writes warning (design P4). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SignOutControlTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<String>()

    private fun setControl(state: SignOutUiState = SignOutUiState()) {
        composeRule.setContent {
            SignOutControl(
                state = state,
                onSignOutRequested = { events += "request" },
                onSignOutConfirmed = { events += "confirm" },
                onSignOutCancelled = { events += "cancel" }
            )
        }
    }

    @Test
    fun `the sign-out action forwards the request and no dialog is shown`() {
        setControl()

        composeRule.onNodeWithTag(SignOutTags.BUTTON).assertIsDisplayed().performClick()

        assertEquals(listOf("request"), events)
        composeRule.onNodeWithTag(SignOutTags.WARNING_DIALOG).assertDoesNotExist()
    }

    @Test
    fun `the warning says unsynced changes will be lost and forwards confirm and cancel`() {
        setControl(SignOutUiState(showWarning = true))

        composeRule.onNodeWithTag(SignOutTags.WARNING_DIALOG).assertIsDisplayed()
        composeRule.onNodeWithText(
            "Some of your changes have not been synced yet. " +
                "If you sign out now, those unsynced changes will be lost."
        ).assertIsDisplayed()
        composeRule.onNodeWithTag(SignOutTags.CONFIRM_BUTTON).performClick()
        composeRule.onNodeWithTag(SignOutTags.CANCEL_BUTTON).performClick()

        assertEquals(listOf("confirm", "cancel"), events)
    }

    @Test
    fun `a failed sign-out shows the error`() {
        setControl(SignOutUiState(failed = true))
        composeRule.onNodeWithTag(SignOutTags.ERROR).assertIsDisplayed()
    }

    @Test
    fun `while signing out the action is disabled and no error is shown`() {
        setControl(SignOutUiState(isWorking = true))

        composeRule.onNodeWithTag(SignOutTags.BUTTON).assertIsNotEnabled()
        composeRule.onNodeWithTag(SignOutTags.ERROR).assertDoesNotExist()
    }
}

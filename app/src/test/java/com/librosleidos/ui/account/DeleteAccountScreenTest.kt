package com.librosleidos.ui.account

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

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DeleteAccountScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun show(
        state: DeleteAccountUiState,
        onConfirmationChanged: (String) -> Unit = {},
        onDelete: () -> Unit = {},
        onCancel: () -> Unit = {}
    ) = composeTestRule.setContent {
        DeleteAccountScreen(state, onConfirmationChanged, onDelete, onCancel)
    }

    @Test
    fun `the irreversible loss is stated and deleting is disabled until confirmed`() {
        show(DeleteAccountUiState())

        composeTestRule.onNodeWithTag(DeleteAccountTags.WARNING).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DeleteAccountTags.CONFIRM_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun `deleting is enabled once confirmed and is forwarded`() {
        var deleted = false
        show(
            DeleteAccountUiState(confirmation = DeleteAccountMessages.CONFIRM_WORD),
            onDelete = { deleted = true }
        )

        composeTestRule.onNodeWithTag(
            DeleteAccountTags.CONFIRM_BUTTON
        ).assertIsEnabled().performClick()

        assertTrue(deleted)
    }

    @Test
    fun `typing and cancelling are forwarded`() {
        var typed = ""
        var cancelled = false
        show(DeleteAccountUiState(), onConfirmationChanged = { typed = it }, onCancel = {
            cancelled =
                true
        })

        composeTestRule.onNodeWithTag(DeleteAccountTags.CONFIRMATION_FIELD).performTextInput("DEL")
        composeTestRule.onNodeWithTag(DeleteAccountTags.CANCEL_BUTTON).performClick()

        assertEquals("DEL", typed)
        assertTrue(cancelled)
    }

    @Test
    fun `progress is shown and deleting is disabled while working`() {
        show(
            DeleteAccountUiState(
                confirmation = DeleteAccountMessages.CONFIRM_WORD,
                isDeleting = true
            )
        )

        composeTestRule.onNodeWithTag(DeleteAccountTags.PROGRESS).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DeleteAccountTags.CONFIRM_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun `the message is shown`() {
        show(DeleteAccountUiState(message = DeleteAccountMessages.NEEDS_CONNECTION))

        composeTestRule.onNodeWithTag(DeleteAccountTags.MESSAGE).assertIsDisplayed()
    }

    @Test
    fun `the password dialog forwards the typed password and the cancel`() {
        var submitted: String? = null
        var cancelled = false
        composeTestRule.setContent {
            PasswordPromptDialog(
                request = PasswordRequest("a@b.c"),
                onSubmit = { submitted = it },
                onCancel = { cancelled = true }
            )
        }

        composeTestRule.onNodeWithTag(DeleteAccountTags.PASSWORD_FIELD).performTextInput("secret")
        composeTestRule.onNodeWithTag(DeleteAccountTags.PASSWORD_CONFIRM).performClick()
        composeTestRule.onNodeWithTag(DeleteAccountTags.PASSWORD_CANCEL).performClick()

        assertEquals("secret", submitted)
        assertTrue(cancelled)
    }
}

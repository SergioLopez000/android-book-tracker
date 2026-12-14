package com.librosleidos.ui.lists

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class JoinScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun typedCodeAndJoinAreForwarded() {
        var typed = ""
        var joined = false
        composeTestRule.setContent {
            JoinScreen(
                state = JoinUiState(),
                onCodeChanged = { typed = it },
                onJoin = { joined = true }
            )
        }

        composeTestRule.onNodeWithTag(ListsTags.JOIN_CODE_FIELD).performTextInput("abcd")
        composeTestRule.onNodeWithTag(ListsTags.JOIN_CONFIRM_BUTTON).performClick()

        assertEquals("abcd", typed)
        assertTrue(joined)
    }

    @Test
    fun messageIsShown() {
        composeTestRule.setContent {
            JoinScreen(
                state = JoinUiState(message = ListsMessages.INVITE_EXPIRED),
                onCodeChanged = {},
                onJoin = {}
            )
        }

        composeTestRule.onNodeWithTag(ListsTags.JOIN_MESSAGE).assertIsDisplayed()
    }

    @Test
    fun inviteShowsCodeAndExpiryAndOffersCopyAndShare() {
        var copied = false
        var shared = false
        composeTestRule.setContent {
            InviteScreen(
                state = InviteUiState(
                    code = "ABCDEFGH2345",
                    expiresAt = Instant.parse("2026-03-08T10:00:00Z"),
                    isLoading = false
                ),
                onCopy = { copied = true },
                onShare = { shared = true },
                onRetry = {}
            )
        }

        composeTestRule.onNodeWithTag(ListsTags.INVITE_CODE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ListsTags.INVITE_EXPIRY).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ListsTags.INVITE_COPY_BUTTON).performClick()
        composeTestRule.onNodeWithTag(ListsTags.INVITE_SHARE_BUTTON).performClick()

        assertTrue(copied)
        assertTrue(shared)
    }

    @Test
    fun inviteFailureShowsMessageAndRetry() {
        var retried = false
        composeTestRule.setContent {
            InviteScreen(
                state = InviteUiState(isLoading = false, message = ListsMessages.NEEDS_CONNECTION),
                onCopy = {},
                onShare = {},
                onRetry = { retried = true }
            )
        }

        composeTestRule.onNodeWithTag(ListsTags.INVITE_MESSAGE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ListsTags.INVITE_RETRY_BUTTON).performClick()
        assertTrue(retried)
    }

    @Test
    fun listsScreenOffersJoining() {
        var join = false
        composeTestRule.setContent {
            ListsScreen(
                state = ListsUiState(isLoading = false),
                onOpen = {},
                onCreateRequested = {},
                onCreateDismissed = {},
                onCreateConfirmed = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {},
                onJoinRequested = { join = true }
            )
        }
        composeTestRule.onNodeWithTag(ListsTags.JOIN_BUTTON).performClick()
        assertTrue(join)
    }

    @Test
    fun detailScreenOffersInviting() {
        var invite = false
        composeTestRule.setContent {
            ListDetailScreen(
                state = ListDetailUiState<Book>(),
                onAddBook = {},
                onBookClicked = {},
                onRemoveMember = {},
                onCopyRequested = {},
                onCopyDismissed = {},
                onCopyBook = {},
                onInviteRequested = { invite = true }
            )
        }
        composeTestRule.onNodeWithTag(ListsTags.INVITE_BUTTON).performClick()
        assertTrue(invite)
    }
}

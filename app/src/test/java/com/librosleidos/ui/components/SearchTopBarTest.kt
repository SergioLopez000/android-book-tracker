package com.librosleidos.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Tasks 1.2.1 / 1.2.2 (design D7, D12). Spec: book-search "Top-Bar Search
 * Field" (Open the search, Keyboard search action, Other screens unchanged,
 * Reopen starts empty) and "Search Accessibility" (Labels announced). S2, S6.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SearchTopBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val title = "Rincón de lectura"
    private val tags = SearchTags(
        button = "test_search_button",
        field = "test_search_field",
        closeButton = "test_search_close_button"
    )

    private val opens = mutableListOf<Unit>()
    private val queries = mutableListOf<String>()
    private val closes = mutableListOf<Unit>()

    /** A stateful host: open shows the field, close clears the query and hides it. */
    @Composable
    private fun StatefulBar(initiallyOpen: Boolean = false) {
        var isOpen by remember { mutableStateOf(initiallyOpen) }
        var query by remember { mutableStateOf("") }
        SearchTopBar(
            title = title,
            spec = TopBarSearchSpec(
                owner = this,
                isOpen = isOpen,
                query = query,
                onOpen = {
                    opens += Unit
                    isOpen = true
                },
                onQueryChange = {
                    queries += it
                    query = it
                },
                onClose = {
                    closes += Unit
                    isOpen = false
                    query = ""
                },
                tags = tags
            )
        )
    }

    @Test
    fun noSpec_showsOnlyTheTitle() {
        composeTestRule.setContent { SearchTopBar(title = title, spec = null) }

        composeTestRule.onNodeWithText(title).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()
        composeTestRule.onNodeWithTag(tags.button).assertDoesNotExist()
        composeTestRule.onNodeWithTag(tags.field).assertDoesNotExist()
    }

    @Test
    fun closedSpec_showsTitleAndMagnifier_clickOpens() {
        composeTestRule.setContent { StatefulBar() }

        composeTestRule.onNodeWithText(title).assertIsDisplayed()
        composeTestRule.onNodeWithTag(tags.field).assertDoesNotExist()
        composeTestRule.onNodeWithTag(tags.closeButton).assertDoesNotExist()
        composeTestRule.onNodeWithTag(tags.button)
            .assertContentDescriptionEquals("Search books")
            .performClick()

        assertEquals(1, opens.size)
        composeTestRule.onNodeWithText(title).assertDoesNotExist()
        composeTestRule.onNodeWithTag(tags.button).assertDoesNotExist()
        composeTestRule.onNodeWithTag(tags.field).assertIsDisplayed()
    }

    @Test
    fun openSpec_showsFocusedLabelledField_typingReportsQuery() {
        composeTestRule.setContent { StatefulBar(initiallyOpen = true) }

        composeTestRule.onNodeWithText(title).assertDoesNotExist()
        composeTestRule.onNodeWithTag(tags.field)
            .assertContentDescriptionEquals("Search by title or author")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ImeAction, ImeAction.Search))
            .assertIsFocused()
        composeTestRule.onNodeWithText("Search by title or author", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(tags.closeButton)
            .assertContentDescriptionEquals("Close search")

        composeTestRule.onNodeWithTag(tags.field).performTextInput("ray")

        assertEquals(listOf("ray"), queries)
        composeTestRule.onNodeWithTag(tags.field).assertTextEquals("ray")
    }

    @Test
    fun keyboardSearchAction_keepsQueryAndDoesNotClose() {
        composeTestRule.setContent { StatefulBar(initiallyOpen = true) }
        composeTestRule.onNodeWithTag(tags.field).performTextInput("ray")

        composeTestRule.onNodeWithTag(tags.field).performImeAction()

        assertEquals(0, closes.size)
        assertEquals(listOf("ray"), queries)
        composeTestRule.onNodeWithTag(tags.field).assertTextEquals("ray")
        composeTestRule.onNodeWithTag(tags.closeButton).assertIsDisplayed()
    }

    @Test
    fun closeButton_callsOnClose_andRestoresTitleAndMagnifier() {
        composeTestRule.setContent { StatefulBar(initiallyOpen = true) }
        composeTestRule.onNodeWithTag(tags.field).performTextInput("ray")

        composeTestRule.onNodeWithContentDescription("Close search").performClick()

        assertEquals(1, closes.size)
        composeTestRule.onNodeWithTag(tags.field).assertDoesNotExist()
        composeTestRule.onNodeWithTag(tags.closeButton).assertDoesNotExist()
        composeTestRule.onNodeWithText(title).assertIsDisplayed()
        composeTestRule.onNodeWithTag(tags.button).assertIsDisplayed()
    }

    @Test
    fun reopen_startsWithAnEmptyField() {
        composeTestRule.setContent { StatefulBar() }
        composeTestRule.onNodeWithTag(tags.button).performClick()
        composeTestRule.onNodeWithTag(tags.field).performTextInput("ray")
        composeTestRule.onNodeWithTag(tags.closeButton).performClick()

        composeTestRule.onNodeWithTag(tags.button).performClick()

        composeTestRule.onNodeWithTag(tags.field)
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(""))
            )
        composeTestRule.onNodeWithText("Search by title or author", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    private fun movieSpec(isOpen: Boolean) = TopBarSearchSpec(
        owner = this,
        onOpen = {},
        onQueryChange = {},
        onClose = {},
        tags = tags,
        isOpen = isOpen,
        labels = SearchLabels(button = "Search movies", field = "Search by title or director")
    )

    /** Slice 7 task 7.1 (design D12). Spec: movie-library "Search Movies" (labels). S7. */
    @Test
    fun customLabels_closed_announceTheMagnifierLabel() {
        composeTestRule.setContent { SearchTopBar(title = title, spec = movieSpec(false)) }

        composeTestRule.onNodeWithTag(tags.button).assertContentDescriptionEquals("Search movies")
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()
    }

    @Test
    fun customLabels_open_announceTheFieldLabelAndPlaceholder() {
        composeTestRule.setContent { SearchTopBar(title = title, spec = movieSpec(true)) }

        composeTestRule.onNodeWithTag(tags.field)
            .assertContentDescriptionEquals("Search by title or director")
        composeTestRule.onNodeWithText("Search by title or director", useUnmergedTree = true)
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(tags.closeButton)
            .assertContentDescriptionEquals("Close search")
    }

    @Test
    fun defaultLabels_areTheBookLabels() {
        assertEquals(
            SearchLabels(button = "Search books", field = "Search by title or author"),
            SearchLabels()
        )
    }

    @Test
    fun actionButtons_haveA48dpTouchTarget() {
        composeTestRule.setContent { StatefulBar() }

        composeTestRule.onNodeWithTag(tags.button)
            .assertTouchHeightIsEqualTo(48.dp)
            .assertTouchWidthIsEqualTo(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag(tags.closeButton)
            .assertTouchHeightIsEqualTo(48.dp)
            .assertTouchWidthIsEqualTo(48.dp)
    }
}

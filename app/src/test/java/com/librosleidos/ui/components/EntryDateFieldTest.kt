package com.librosleidos.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The shared date field (want-to-read slice 7a): shows yyyy-MM-dd, opens the
 * picker preset to the value, future days are not selectable, and dismissing
 * the picker keeps the date. Labels and tags come from the caller.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EntryDateFieldTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val today = LocalDate.of(2025, 3, 1)
    private val picked = LocalDate.of(2025, 2, 22)
    private val dates = mutableListOf<LocalDate>()
    private val tags = EntryDateFieldTags(
        field = "test_date_field",
        dialog = "test_date_dialog",
        confirm = "test_date_confirm_button"
    )

    private fun show(date: LocalDate = picked) {
        composeTestRule.setContent {
            var current by remember { mutableStateOf(date) }
            EntryDateField(
                date = current,
                today = today,
                label = "Date finished",
                actionLabel = "Choose date finished",
                tags = tags,
                onDateChanged = {
                    dates += it
                    current = it
                }
            )
        }
    }

    private fun millis(date: LocalDate) =
        date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun showsTheCallerLabelAndTheDateAsIsoText() {
        show()

        composeTestRule.onNodeWithText("Date finished").assertExists()
        composeTestRule.onNodeWithTag(tags.field).assertTextContains("2025-02-22")
    }

    @Test
    fun tappingTheFieldOpensThePickerWithTheCallerTag() {
        show()

        composeTestRule.onNodeWithTag(tags.field).performClick()

        composeTestRule.onNodeWithTag(tags.dialog).assertIsDisplayed()
    }

    @Test
    fun theActionIconUsesTheCallerLabel_andConfirmingKeepsThePresetDate() {
        show()

        composeTestRule.onNodeWithContentDescription("Choose date finished")
            .assertHasClickAction().performClick()
        composeTestRule.onNodeWithTag(tags.confirm).performClick()

        assertEquals(listOf(picked), dates)
        composeTestRule.onNodeWithTag(tags.dialog).assertDoesNotExist()
    }

    @Test
    fun dismissingThePickerKeepsTheDate() {
        show()

        composeTestRule.onNodeWithTag(tags.field).performClick()
        composeTestRule.onNodeWithText("Close").performClick()

        assertTrue(dates.isEmpty())
        composeTestRule.onNodeWithTag(tags.dialog).assertDoesNotExist()
        composeTestRule.onNodeWithTag(tags.field).assertTextContains("2025-02-22")
    }

    @Test
    fun daysAfterTodayAreNotSelectable() {
        val selectable = notAfter(today)

        assertFalse(selectable.isSelectableDate(millis(today.plusDays(1))))
        assertTrue(selectable.isSelectableDate(millis(today)))
        assertTrue(selectable.isSelectableDate(millis(today.minusDays(1))))
        assertFalse(selectable.isSelectableYear(today.year + 1))
        assertTrue(selectable.isSelectableYear(today.year))
    }
}

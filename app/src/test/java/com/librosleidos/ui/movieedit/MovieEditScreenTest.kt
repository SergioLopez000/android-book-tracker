package com.librosleidos.ui.movieedit

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.ui.CoilTestRule
import com.librosleidos.ui.components.notAfter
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
 * Spec movie-entry "Choose Date Watched", "Movie Entry Accessibility and
 * Tags", "Edit Existing Movie" (movies-section design D13, D16).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MovieEditScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val coilTestRule = CoilTestRule()

    private val today = LocalDate.of(2025, 3, 1)
    private val picked = LocalDate.of(2025, 2, 22)
    private val dates = mutableListOf<LocalDate>()
    private var saved = false
    private var cancelled = false
    private val titles = mutableListOf<String>()
    private val years = mutableListOf<String>()

    private fun show(state: MovieEditUiState = MovieEditUiState(dateWatched = today)) {
        composeTestRule.setContent {
            MovieEditScreen(
                state = state,
                onTitleChanged = { titles += it },
                onDirectorChanged = {},
                onYearChanged = { years += it },
                onDateWatchedChanged = { dates += it },
                onRatingChanged = {},
                onReviewChanged = {},
                onSaveRequested = { saved = true },
                onCancelRequested = { cancelled = true },
                today = today
            )
        }
    }

    @Test
    fun fieldsAreLabelledAndTagged_withNoMetadataLookup() {
        show()

        listOf("Title", "Director", "Year", "Date watched", "Comment", "Cancel", "Save")
            .forEach { composeTestRule.onNodeWithText(it).assertExists() }
        listOf(
            MovieEditTags.TITLE_FIELD, MovieEditTags.DIRECTOR_FIELD, MovieEditTags.YEAR_FIELD,
            MovieEditTags.DATE_FIELD, MovieEditTags.REVIEW_FIELD, MovieEditTags.CANCEL_BUTTON,
            MovieEditTags.SAVE_BUTTON, MovieEditTags.RATING_SLIDER, MovieEditTags.RATING_READOUT
        ).forEach { composeTestRule.onNodeWithTag(it).assertExists() }
        composeTestRule.onNodeWithText("Search").assertDoesNotExist()
        composeTestRule.onNodeWithText("Search by title").assertDoesNotExist()
    }

    @Test
    fun ratingSliderAnnouncesNotRated() {
        show()

        composeTestRule.onNodeWithTag(MovieEditTags.RATING_SLIDER)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Not rated"))
    }

    @Test
    fun yearFieldUsesTheNumberKeyboard_andForwardsTyping() {
        show()

        assertEquals(KeyboardType.Number, YearKeyboardOptions.keyboardType)
        composeTestRule.onNodeWithTag(MovieEditTags.YEAR_FIELD).performTextInput("1999")
        assertEquals(listOf("1999"), years)
    }

    @Test
    fun typingTheTitleForwardsIt() {
        show()

        composeTestRule.onNodeWithTag(MovieEditTags.TITLE_FIELD).performTextInput("Past Lives")
        assertEquals(listOf("Past Lives"), titles)
    }

    @Test
    fun saveAndCancelInvokeTheirCallbacks_andAreAtLeast48dp() {
        show()

        val save = composeTestRule.onNodeWithTag(MovieEditTags.SAVE_BUTTON).performScrollTo()
        save.assertHeightIsAtLeast(48.dp).performClick()
        val cancel = composeTestRule.onNodeWithTag(MovieEditTags.CANCEL_BUTTON)
        cancel.assertHeightIsAtLeast(48.dp).performClick()
        assertTrue(saved)
        assertTrue(cancelled)
    }

    private fun millis(date: LocalDate) =
        date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun dateFieldShowsTheDateAndOpensThePickerOnTap() {
        show(MovieEditUiState(dateWatched = picked))

        composeTestRule.onNodeWithTag(MovieEditTags.DATE_FIELD)
            .assertTextContains("2025-02-22")
            .performClick()
        composeTestRule.onNodeWithTag(MovieEditTags.DATE_DIALOG).assertIsDisplayed()
    }

    @Test
    fun theChooseDateIconOpensThePicker_andConfirmingKeepsThePresetDate() {
        show(MovieEditUiState(dateWatched = picked))

        composeTestRule.onNodeWithContentDescription("Choose date watched")
            .assertHasClickAction().performClick()
        composeTestRule.onNodeWithTag(MovieEditTags.DATE_CONFIRM_BUTTON).performClick()

        assertEquals(listOf(picked), dates)
        composeTestRule.onNodeWithTag(MovieEditTags.DATE_DIALOG).assertDoesNotExist()
    }

    @Test
    fun dismissingThePickerKeepsTheDate() {
        show(MovieEditUiState(dateWatched = picked))

        composeTestRule.onNodeWithTag(MovieEditTags.DATE_FIELD).performClick()
        composeTestRule.onNodeWithText("Close").performClick()

        assertTrue(dates.isEmpty())
        composeTestRule.onNodeWithTag(MovieEditTags.DATE_DIALOG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.DATE_FIELD).assertTextContains("2025-02-22")
    }

    @Test
    fun daysAfterTodayAreNotSelectable() {
        val selectable = notAfter(today)

        assertFalse(selectable.isSelectableDate(millis(today.plusDays(1))))
        assertTrue(selectable.isSelectableDate(millis(today)))
        assertTrue(selectable.isSelectableDate(millis(today.minusDays(1))))
    }

    @Test
    fun fieldErrorsRenderUnderTheirFieldsWithTheirTags() {
        val messages = mapOf(
            MovieEditField.TITLE to "Title is required.",
            MovieEditField.YEAR to "Year must be a whole number from 1888 to 2025.",
            MovieEditField.RATING to "Rating must be a whole number from 1 to 10.",
            MovieEditField.DATE_WATCHED to "Date watched cannot be in the future."
        )
        show(MovieEditUiState(dateWatched = today, fieldErrors = messages))

        messages.forEach { (field, message) ->
            composeTestRule.onNodeWithTag(MovieEditTags.error(field)).assert(hasText(message))
        }
    }

    @Test
    fun notFoundShowsTheMessageAndBack() {
        show(MovieEditUiState(dateWatched = today, notFound = true))

        composeTestRule.onNodeWithTag(MovieEditTags.NOT_FOUND)
            .assert(hasText("This movie could not be found."))
        composeTestRule.onNodeWithTag(MovieEditTags.NOT_FOUND_BACK_BUTTON).performClick()
        assertTrue(cancelled)
        composeTestRule.onNodeWithTag(MovieEditTags.TITLE_FIELD).assertDoesNotExist()
    }

    private val posterUrl = "https://image.tmdb.org/t/p/w185/abc.jpg"
    private var posterCleared = false

    private fun showWithPoster(url: String?) {
        composeTestRule.setContent {
            MovieEditScreen(
                state = MovieEditUiState(title = "Alien", posterUrl = url, dateWatched = today),
                onTitleChanged = {},
                onDirectorChanged = {},
                onYearChanged = {},
                onDateWatchedChanged = {},
                onRatingChanged = {},
                onReviewChanged = {},
                onSaveRequested = {},
                onCancelRequested = {},
                onPosterCleared = { posterCleared = true },
                today = today
            )
        }
    }

    @Test
    fun poster_isAnnouncedWithTheTitleAndCanBeRemoved() {
        showWithPoster(posterUrl)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(MovieEditTags.POSTER).performScrollTo().assertExists()
        composeTestRule.onNodeWithContentDescription("Alien poster").assertExists()
        composeTestRule.onNodeWithTag(MovieEditTags.POSTER_CLEAR_BUTTON).performScrollTo()
            .assertTextContains("Remove poster").performClick()
        assertTrue(posterCleared)
    }

    @Test
    fun noPoster_showsNeitherThePreviewNorTheRemoveAction() {
        showWithPoster(null)

        composeTestRule.onNodeWithTag(MovieEditTags.POSTER).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.POSTER_CLEAR_BUTTON).assertDoesNotExist()
    }

    // --- want-to-read slice 8 (spec movie-entry "Movie Status", "Move a Movie Back to Want to
    // Watch", "Movie Status Tags"; design D12, D13) ---

    private val statuses = mutableListOf<EntryStatus>()

    private fun showStatus(state: MovieEditUiState) {
        composeTestRule.setContent {
            MovieEditScreen(
                state = state,
                onTitleChanged = {},
                onDirectorChanged = {},
                onYearChanged = {},
                onDateWatchedChanged = {},
                onRatingChanged = {},
                onReviewChanged = {},
                onSaveRequested = {},
                onCancelRequested = {},
                onStatusChanged = { statuses += it },
                today = today
            )
        }
    }

    private val wishlistState = MovieEditUiState(
        title = "Perfect Days",
        year = "2023",
        posterUrl = posterUrl,
        dateWatched = null,
        status = EntryStatus.WISHLIST,
        statusEditable = true
    )

    @Test
    fun statusNotEditable_rendersNoStatusControl() {
        showStatus(MovieEditUiState(dateWatched = today))

        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_FINISHED).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_WISHLIST).assertDoesNotExist()
        composeTestRule.onNodeWithText("Status").assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.DATE_FIELD).assertExists()
    }

    @Test
    fun statusEditable_watchedSelected_announcesWatchedSelectedAndWantToWatchNot() {
        showStatus(MovieEditUiState(dateWatched = today, statusEditable = true))

        composeTestRule.onNodeWithText("Status").assertExists()
        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_FINISHED)
            .assertTextContains("Watched").assertIsSelected()
        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_WISHLIST)
            .assertTextContains("Want to watch").assertIsNotSelected()
    }

    @Test
    fun statusEditable_wantToWatchSelected_announcesTheOppositeSelection() {
        showStatus(wishlistState)

        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_FINISHED).assertIsNotSelected()
        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_WISHLIST).assertIsSelected()
    }

    @Test
    fun selectingAStatusReportsIt() {
        showStatus(MovieEditUiState(dateWatched = today, statusEditable = true))

        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_WISHLIST).performClick()

        assertEquals(listOf(EntryStatus.WISHLIST), statuses)
    }

    @Test
    fun wantToWatch_hidesDateRatingAndComment_andKeepsTitleDirectorYearAndPoster() {
        showStatus(wishlistState)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(MovieEditTags.DATE_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.RATING_SLIDER).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.REVIEW_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.TITLE_FIELD).assertExists()
        composeTestRule.onNodeWithTag(MovieEditTags.DIRECTOR_FIELD).assertExists()
        composeTestRule.onNodeWithTag(MovieEditTags.YEAR_FIELD).assertTextContains("2023")
        composeTestRule.onNodeWithTag(MovieEditTags.POSTER).performScrollTo().assertExists()
        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_WARNING).assertDoesNotExist()
    }

    @Test
    fun watchedMovieMovedToWantToWatch_showsTheWarning() {
        showStatus(
            MovieEditUiState(
                id = "m7",
                rating = 5,
                dateWatched = picked,
                status = EntryStatus.WISHLIST,
                loadedStatus = EntryStatus.FINISHED,
                statusEditable = true
            )
        )

        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_WARNING).assertTextContains(
            "Saving as want to watch removes the date watched, the rating and the comment."
        )
    }

    @Test
    fun statusRejection_isShownUnderTheStatusControl() {
        showStatus(
            MovieEditUiState(
                dateWatched = today,
                statusEditable = true,
                fieldErrors = mapOf(MovieEditField.STATUS to "Lists only hold watched movies.")
            )
        )

        composeTestRule.onNodeWithTag(MovieEditTags.error(MovieEditField.STATUS))
            .assertTextContains("Lists only hold watched movies.")
    }
}

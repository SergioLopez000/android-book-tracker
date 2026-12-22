package com.librosleidos.ui.edit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.BookMetadata
import com.librosleidos.domain.model.EntryStatus
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Task 6.3 (design: container/presentational split — stateless
 * `*Screen(state, onEvent)` directly testable). Spec: "Add Book Manually",
 * "Edit Existing Book", "Selection prefills form"; rating-scale "Stepped Slider
 * Input" and "Empty Rating and Clear" (design D7, D10, D12).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BookEditScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val noOpState = BookEditUiState()

    @Test
    fun manualEntry_fillingFieldsAndSaving_invokesOnSaveRequestedWithoutLookup() {
        var savedInvoked = false
        var searchRequested = false
        val ratings = mutableListOf<Int?>()
        composeTestRule.setContent {
            BookEditScreen(
                state = noOpState,
                onTitleChanged = {},
                onAuthorChanged = {},
                onRatingChanged = { ratings += it },
                onReviewChanged = {},
                onSearchQueryChanged = {},
                onSearchRequested = { searchRequested = true },
                onResultSelected = {},
                onSaveRequested = { savedInvoked = true },
                onCancelRequested = {}
            )
        }

        composeTestRule.onNodeWithText("Title").performTextInput("Dune")
        composeTestRule.onNodeWithTag(BookEditTags.RATING_SLIDER)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
        composeTestRule.onNodeWithText("Save").performScrollTo().performClick()

        assertEquals(listOf<Int?>(7), ratings)
        assert(savedInvoked) { "expected onSaveRequested to be invoked" }
        assert(!searchRequested) { "manual entry must not trigger a lookup" }
    }

    @Test
    fun blockedSave_showsFieldErrorMessage() {
        composeTestRule.setContent {
            BookEditScreen(
                state = noOpState.copy(
                    fieldErrors = mapOf(
                        BookEditField.RATING to "Rating must be a whole number from 1 to 10."
                    )
                ),
                onTitleChanged = {},
                onAuthorChanged = {},
                onRatingChanged = {},
                onReviewChanged = {},
                onSearchQueryChanged = {},
                onSearchRequested = {},
                onResultSelected = {},
                onSaveRequested = {},
                onCancelRequested = {}
            )
        }

        composeTestRule.onNodeWithText("Rating must be a whole number from 1 to 10.")
            .assertExists()
    }

    @Test
    fun editPrefill_rendersExistingBookValues() {
        composeTestRule.setContent {
            BookEditScreen(
                state = noOpState.copy(
                    id = "7",
                    title = "Neuromancer",
                    author = "William Gibson",
                    review = "Classic cyberpunk."
                ),
                onTitleChanged = {},
                onAuthorChanged = {},
                onRatingChanged = {},
                onReviewChanged = {},
                onSearchQueryChanged = {},
                onSearchRequested = {},
                onResultSelected = {},
                onSaveRequested = {},
                onCancelRequested = {}
            )
        }

        composeTestRule.onNodeWithText("Neuromancer").assertExists()
        composeTestRule.onNodeWithText("William Gibson").assertExists()
        composeTestRule.onNodeWithText("Classic cyberpunk.").assertExists()
    }

    @Test
    fun searchResults_areRenderedAndSelectingInvokesOnResultSelected() {
        val dune = BookMetadata(title = "Dune", author = "Frank Herbert", coverUrl = null)
        var selected: BookMetadata? = null
        composeTestRule.setContent {
            BookEditScreen(
                state = noOpState.copy(search = SearchState.Results(listOf(dune))),
                onTitleChanged = {},
                onAuthorChanged = {},
                onRatingChanged = {},
                onReviewChanged = {},
                onSearchQueryChanged = {},
                onSearchRequested = {},
                onResultSelected = { selected = it },
                onSaveRequested = {},
                onCancelRequested = {}
            )
        }

        composeTestRule.onNodeWithText("Dune — Frank Herbert").performClick()

        assert(selected == dune) {
            "expected onResultSelected to be invoked with the picked result"
        }
    }

    @Test
    fun cancelButton_invokesOnCancelRequested() {
        var cancelled = false
        composeTestRule.setContent {
            BookEditScreen(
                state = noOpState,
                onTitleChanged = {},
                onAuthorChanged = {},
                onRatingChanged = {},
                onReviewChanged = {},
                onSearchQueryChanged = {},
                onSearchRequested = {},
                onResultSelected = {},
                onSaveRequested = {},
                onCancelRequested = { cancelled = true }
            )
        }

        composeTestRule.onNodeWithText("Cancel").performScrollTo().performClick()

        assert(cancelled) { "expected onCancelRequested to be invoked" }
    }

    private fun setEdit(state: BookEditUiState) {
        composeTestRule.setContent {
            BookEditScreen(
                state = state,
                onTitleChanged = {},
                onAuthorChanged = {},
                onRatingChanged = {},
                onReviewChanged = {},
                onSearchQueryChanged = {},
                onSearchRequested = {},
                onResultSelected = {},
                onSaveRequested = {},
                onCancelRequested = {}
            )
        }
    }

    // --- E2E test tags (spec: Edit screen tagged, Test Tag Naming) ---

    @Test
    fun tags_formControls_existWithStableNames() {
        setEdit(noOpState)

        composeTestRule.onNodeWithTag("book_edit_search_field").assertExists()
        composeTestRule.onNodeWithTag("book_edit_search_button").assertExists()
        composeTestRule.onNodeWithTag("book_edit_title_field").assertExists()
        composeTestRule.onNodeWithTag("book_edit_author_field").assertExists()
        composeTestRule.onNodeWithTag("book_edit_review_field").assertExists()
        composeTestRule.onNodeWithTag("book_edit_cancel_button").assertExists()
        composeTestRule.onNodeWithTag("book_edit_save_button").assertExists()
    }

    @Test
    fun newBook_ratingSliderStartsEmpty_withTagsAndNoHalfStarTargets() {
        setEdit(noOpState)

        composeTestRule.onNodeWithTag("book_edit_rating_slider")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Not rated"))
        composeTestRule.onNodeWithTag("book_edit_rating_readout").assertExists()
        composeTestRule.onNodeWithTag("book_edit_rating_clear_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_edit_rating_4_5").assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_edit_rating_0_5").assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_edit_rating_5_0").assertDoesNotExist()
    }

    @Test
    fun ratedBook_clearButtonIsTagged_andEmptiesTheRating() {
        val ratings = mutableListOf<Int?>()
        composeTestRule.setContent {
            BookEditScreen(
                state = noOpState.copy(rating = 7),
                onTitleChanged = {},
                onAuthorChanged = {},
                onRatingChanged = { ratings += it },
                onReviewChanged = {},
                onSearchQueryChanged = {},
                onSearchRequested = {},
                onResultSelected = {},
                onSaveRequested = {},
                onCancelRequested = {}
            )
        }

        composeTestRule.onNodeWithTag("book_edit_rating_slider")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "7 of 10"))
        composeTestRule.onNodeWithTag("book_edit_rating_clear_button")
            .performScrollTo()
            .performClick()

        assertEquals(listOf<Int?>(null), ratings)
    }

    @Test
    fun tags_fieldErrors_existPerField() {
        setEdit(
            noOpState.copy(
                fieldErrors = mapOf(
                    BookEditField.TITLE to "Title is required.",
                    BookEditField.RATING to "Rating must be a whole number from 1 to 10.",
                    BookEditField.DATE_FINISHED to "Date is required."
                )
            )
        )

        composeTestRule.onNodeWithTag("book_edit_error_title").assertExists()
        composeTestRule.onNodeWithTag("book_edit_error_rating").assertExists()
        composeTestRule.onNodeWithTag("book_edit_error_date_finished").assertExists()
    }

    @Test
    fun tags_noFieldErrors_hasNoErrorTags() {
        setEdit(noOpState)

        composeTestRule.onNodeWithTag("book_edit_error_title").assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_edit_error_rating").assertDoesNotExist()
    }

    @Test
    fun tags_searchResults_areIndexed() {
        val dune = BookMetadata(title = "Dune", author = "Frank Herbert", coverUrl = null)
        val emma = BookMetadata(title = "Emma", author = "Jane Austen", coverUrl = null)
        setEdit(noOpState.copy(search = SearchState.Results(listOf(dune, emma))))

        composeTestRule.onNodeWithTag("book_edit_search_result_0").assertExists()
        composeTestRule.onNodeWithTag("book_edit_search_result_1").assertExists()
        composeTestRule.onNodeWithTag("book_edit_search_result_2").assertDoesNotExist()
    }

    @Test
    fun tags_searchStatus_coversEmptyLoadingAndUnavailable() {
        setEdit(noOpState.copy(search = SearchState.Results(emptyList())))
        composeTestRule.onNodeWithTag("book_edit_search_status").assertExists()
    }

    @Test
    fun tags_searchStatus_loadingState() {
        setEdit(noOpState.copy(search = SearchState.Loading))
        composeTestRule.onNodeWithTag("book_edit_search_status").assertExists()
    }

    @Test
    fun tags_searchStatus_unavailableState() {
        setEdit(noOpState.copy(search = SearchState.Unavailable))
        composeTestRule.onNodeWithTag("book_edit_search_status").assertExists()
    }

    @Test
    fun tags_searchStatus_absentWhenIdle() {
        setEdit(noOpState)
        composeTestRule.onNodeWithTag("book_edit_search_status").assertDoesNotExist()
    }

    @Test
    fun notFound_rendersMessageAndBackAction_andInvokesCancel() {
        var backInvoked = false
        composeTestRule.setContent {
            BookEditScreen(
                state = noOpState.copy(notFound = true),
                onTitleChanged = {},
                onAuthorChanged = {},
                onRatingChanged = {},
                onReviewChanged = {},
                onSearchQueryChanged = {},
                onSearchRequested = {},
                onResultSelected = {},
                onSaveRequested = {},
                onCancelRequested = { backInvoked = true }
            )
        }

        composeTestRule.onNodeWithTag(BookEditTags.NOT_FOUND).assertExists()
        composeTestRule.onNodeWithText("This book could not be found.").assertExists()
        composeTestRule.onNodeWithTag(BookEditTags.SAVE_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookEditTags.NOT_FOUND_BACK_BUTTON).performClick()

        assert(backInvoked) { "expected the back action to invoke onCancelRequested" }
    }

    // --- want-to-read slice 7b (spec book-entry "Choose Date Finished", "Book Status",
    // "Move a Book Back to Want to Read", "Book Status Tags"; design D11, D12, D13) ---

    private val today = LocalDate.of(2025, 3, 15)
    private val dates = mutableListOf<LocalDate>()
    private val statuses = mutableListOf<EntryStatus>()

    private fun setForm(state: BookEditUiState) {
        composeTestRule.setContent {
            BookEditScreen(
                state = state,
                onTitleChanged = {},
                onAuthorChanged = {},
                onRatingChanged = {},
                onReviewChanged = {},
                onSearchQueryChanged = {},
                onSearchRequested = {},
                onResultSelected = {},
                onSaveRequested = {},
                onCancelRequested = {},
                onDateFinishedChanged = { dates += it },
                onStatusChanged = { statuses += it },
                today = today
            )
        }
    }

    @Test
    fun readBook_showsDateFinishedWithItsLabelAndStoredDate() {
        setForm(noOpState.copy(dateFinished = LocalDate.of(2024, 11, 3)))

        composeTestRule.onNodeWithText("Date finished").assertExists()
        composeTestRule.onNodeWithTag("book_edit_date_field").assertTextContains("2024-11-03")
    }

    @Test
    fun datePicker_isTagged_presetToTheValue_andConfirmReportsIt() {
        setForm(noOpState.copy(dateFinished = LocalDate.of(2025, 2, 22)))

        composeTestRule.onNodeWithContentDescription("Choose date finished").performClick()
        composeTestRule.onNodeWithTag("book_edit_date_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("book_edit_date_confirm_button").performClick()

        assertEquals(listOf(LocalDate.of(2025, 2, 22)), dates)
    }

    @Test
    fun datePicker_dismissKeepsTheDate() {
        setForm(noOpState.copy(dateFinished = LocalDate.of(2025, 2, 22)))

        composeTestRule.onNodeWithTag("book_edit_date_field").performClick()
        composeTestRule.onNodeWithText("Close").performClick()

        assertEquals(emptyList<LocalDate>(), dates)
        composeTestRule.onNodeWithTag("book_edit_date_field").assertTextContains("2025-02-22")
    }

    @Test
    fun datePicker_daysAfterTodayAreDisabled() {
        setForm(noOpState.copy(dateFinished = today))

        composeTestRule.onNodeWithTag("book_edit_date_field").performClick()

        composeTestRule.onNode(hasText("March 14, 2025", substring = true)).assertIsEnabled()
        composeTestRule.onNode(hasText("March 16, 2025", substring = true)).assertIsNotEnabled()
    }

    @Test
    fun statusNotEditable_rendersNoStatusControl() {
        setForm(noOpState)

        composeTestRule.onNodeWithTag("book_edit_status_finished").assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_edit_status_wishlist").assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_edit_date_field").assertExists()
    }

    @Test
    fun statusEditable_readSelected_announcesReadSelectedAndWantToReadNot() {
        setForm(noOpState.copy(statusEditable = true))

        composeTestRule.onNodeWithText("Status").assertExists()
        composeTestRule.onNodeWithTag("book_edit_status_finished")
            .assertTextContains("Read").assertIsSelected()
        composeTestRule.onNodeWithTag("book_edit_status_wishlist")
            .assertTextContains("Want to read").assertIsNotSelected()
    }

    @Test
    fun statusEditable_wantToReadSelected_announcesTheOppositeSelection() {
        setForm(
            noOpState.copy(
                statusEditable = true,
                status = EntryStatus.WISHLIST,
                dateFinished = null
            )
        )

        composeTestRule.onNodeWithTag("book_edit_status_finished").assertIsNotSelected()
        composeTestRule.onNodeWithTag("book_edit_status_wishlist").assertIsSelected()
    }

    @Test
    fun selectingAStatusReportsIt() {
        setForm(noOpState.copy(statusEditable = true))

        composeTestRule.onNodeWithTag("book_edit_status_wishlist").performClick()

        assertEquals(listOf(EntryStatus.WISHLIST), statuses)
    }

    @Test
    fun wantToRead_hidesDateRatingAndComment_andKeepsTitleAuthorAndLookup() {
        setForm(
            noOpState.copy(
                statusEditable = true,
                status = EntryStatus.WISHLIST,
                dateFinished = null
            )
        )

        composeTestRule.onNodeWithTag("book_edit_date_field").assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_edit_rating_slider").assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_edit_review_field").assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_edit_title_field").assertExists()
        composeTestRule.onNodeWithTag("book_edit_author_field").assertExists()
        composeTestRule.onNodeWithTag("book_edit_search_field").assertExists()
        composeTestRule.onNodeWithTag("book_edit_status_warning").assertDoesNotExist()
    }

    @Test
    fun readBookMovedToWantToRead_showsTheWarning() {
        setForm(
            noOpState.copy(
                id = "7",
                statusEditable = true,
                status = EntryStatus.WISHLIST,
                loadedStatus = EntryStatus.FINISHED,
                rating = 8
            )
        )

        composeTestRule.onNodeWithTag("book_edit_status_warning").assertTextContains(
            "Saving as want to read removes the date finished, the rating and the comment."
        )
    }

    @Test
    fun statusRejection_isShownUnderTheStatusControl() {
        setForm(
            noOpState.copy(
                statusEditable = true,
                fieldErrors = mapOf(BookEditField.STATUS to "Lists only hold read books.")
            )
        )

        composeTestRule.onNodeWithTag(
            "book_edit_error_status"
        ).assertTextContains("Lists only hold read books.")
    }
}

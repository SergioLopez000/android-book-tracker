package com.librosleidos.ui.edit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.BookMetadata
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
}

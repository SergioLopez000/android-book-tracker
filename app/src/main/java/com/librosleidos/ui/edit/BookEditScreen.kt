package com.librosleidos.ui.edit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.BookMetadata
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.ui.components.BookCoverImage
import com.librosleidos.ui.components.EntryDateField
import com.librosleidos.ui.components.EntryDateFieldTags
import com.librosleidos.ui.components.RatingSlider
import com.librosleidos.ui.components.RatingSliderTestTags
import java.time.LocalDate

/**
 * Task 6.3 (design: container/presentational split). Stateless — the
 * container [BookEditRoute] binds [BookEditViewModel] to this composable.
 * Spec: "Add Book via Metadata Lookup", "Add Book Manually", book-entry
 * "Optional Rating", rating-scale "Stepped Slider Input" and "Empty Rating and
 * Clear" (the rating is set with [RatingSlider], design D7, D10), "Edit
 * Existing Book", "Autofill Editable Fields".
 *
 * want-to-read (design D11, D12, D13; spec book-entry "Book Status", "Choose
 * Date Finished", "Move a Book Back to Want to Read", "Book Status Tags"): the
 * "Status" control shows only when [BookEditUiState.statusEditable]; "Want to
 * read" hides the date finished, rating and comment. [today] bounds the date
 * picker.
 */
@Suppress("LongParameterList")
@Composable
fun BookEditScreen(
    state: BookEditUiState,
    onTitleChanged: (String) -> Unit,
    onAuthorChanged: (String) -> Unit,
    onRatingChanged: (Int?) -> Unit,
    onReviewChanged: (String) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSearchRequested: () -> Unit,
    onResultSelected: (BookMetadata) -> Unit,
    onSaveRequested: () -> Unit,
    onCancelRequested: () -> Unit,
    modifier: Modifier = Modifier,
    onDateFinishedChanged: (LocalDate) -> Unit = {},
    onStatusChanged: (EntryStatus) -> Unit = {},
    today: LocalDate = LocalDate.now()
) {
    if (state.notFound) {
        NotFoundContent(onBackRequested = onCancelRequested, modifier = modifier)
        return
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        BookCoverImage(
            coverUrl = state.coverUrl,
            contentDescription = "${state.title} cover",
            modifier = Modifier.size(96.dp)
        )

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchQueryChanged,
            modifier = Modifier.testTag(BookEditTags.SEARCH_FIELD),
            label = { Text("Search by title") }
        )
        Button(
            onClick = onSearchRequested,
            modifier = Modifier.testTag(BookEditTags.SEARCH_BUTTON)
        ) { Text("Search") }

        SearchResults(search = state.search, onResultSelected = onResultSelected)

        OutlinedTextField(
            value = state.title,
            onValueChange = onTitleChanged,
            modifier = Modifier.testTag(BookEditTags.TITLE_FIELD),
            label = { Text("Title") }
        )
        state.fieldErrors[BookEditField.TITLE]?.let { ErrorText(BookEditField.TITLE, it) }

        OutlinedTextField(
            value = state.author,
            onValueChange = onAuthorChanged,
            modifier = Modifier.testTag(BookEditTags.AUTHOR_FIELD),
            label = { Text("Author") }
        )

        if (state.statusEditable) StatusChoice(state.status, onStatusChanged)
        state.fieldErrors[BookEditField.STATUS]?.let { ErrorText(BookEditField.STATUS, it) }
        if (state.statusWarningShown) {
            Text(
                "Saving as want to read removes the date finished, the rating and the comment.",
                modifier = Modifier.testTag(BookEditTags.STATUS_WARNING)
            )
        }

        if (state.status == EntryStatus.FINISHED) {
            FinishedFields(state, today, onDateFinishedChanged, onRatingChanged, onReviewChanged)
        }

        state.fieldErrors[BookEditField.DATE_FINISHED]?.let {
            ErrorText(BookEditField.DATE_FINISHED, it)
        }

        Row {
            TextButton(
                onClick = onCancelRequested,
                modifier = Modifier.testTag(BookEditTags.CANCEL_BUTTON)
            ) { Text("Cancel") }
            Button(
                onClick = onSaveRequested,
                enabled = !state.isSaving,
                modifier = Modifier.testTag(BookEditTags.SAVE_BUTTON)
            ) { Text("Save") }
        }
    }
}

/** The "Status" single choice: "Read" / "Want to read", each announcing its selected state. */
@Composable
private fun StatusChoice(status: EntryStatus, onStatusChanged: (EntryStatus) -> Unit) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text("Status")
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            StatusOptions.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = status == option.status,
                    onClick = { onStatusChanged(option.status) },
                    shape = SegmentedButtonDefaults.itemShape(index, StatusOptions.size),
                    modifier = Modifier.testTag(option.tag),
                    label = { Text(option.label) }
                )
            }
        }
    }
}

private class StatusOption(val status: EntryStatus, val label: String, val tag: String)

private val StatusOptions = listOf(
    StatusOption(EntryStatus.FINISHED, "Read", BookEditTags.STATUS_FINISHED),
    StatusOption(EntryStatus.WISHLIST, "Want to read", BookEditTags.STATUS_WISHLIST)
)

/** Date finished, rating and comment: shown only while "Read" is selected (spec S4, S13). */
@Composable
private fun FinishedFields(
    state: BookEditUiState,
    today: LocalDate,
    onDateFinishedChanged: (LocalDate) -> Unit,
    onRatingChanged: (Int?) -> Unit,
    onReviewChanged: (String) -> Unit
) {
    Column {
        EntryDateField(
            date = state.dateFinished ?: today,
            today = today,
            label = "Date finished",
            actionLabel = "Choose date finished",
            tags = DateFinishedTags,
            onDateChanged = onDateFinishedChanged
        )

        RatingSlider(
            value = state.rating,
            onValueChange = onRatingChanged,
            modifier = Modifier.fillMaxWidth(),
            testTags = EditRatingTags
        )
        state.fieldErrors[BookEditField.RATING]?.let { ErrorText(BookEditField.RATING, it) }

        OutlinedTextField(
            value = state.review,
            onValueChange = onReviewChanged,
            modifier = Modifier.testTag(BookEditTags.REVIEW_FIELD),
            label = { Text("Comment") }
        )
    }
}

private val DateFinishedTags = EntryDateFieldTags(
    field = BookEditTags.DATE_FIELD,
    dialog = BookEditTags.DATE_DIALOG,
    confirm = BookEditTags.DATE_CONFIRM_BUTTON
)

private val EditRatingTags = RatingSliderTestTags(
    slider = BookEditTags.RATING_SLIDER,
    readout = BookEditTags.RATING_READOUT,
    clear = BookEditTags.RATING_CLEAR_BUTTON
)

@Composable
private fun NotFoundContent(onBackRequested: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text(
            "This book could not be found.",
            modifier = Modifier.testTag(BookEditTags.NOT_FOUND)
        )
        TextButton(
            onClick = onBackRequested,
            modifier = Modifier.testTag(BookEditTags.NOT_FOUND_BACK_BUTTON)
        ) { Text("Back") }
    }
}

@Composable
private fun SearchResults(search: SearchState, onResultSelected: (BookMetadata) -> Unit) {
    when (search) {
        is SearchState.Results -> if (search.results.isEmpty()) {
            Text(
                "No matches found. You can still enter the details manually.",
                modifier = Modifier.testTag(BookEditTags.SEARCH_STATUS)
            )
        } else {
            Column {
                search.results.forEachIndexed { index, result ->
                    TextButton(
                        onClick = { onResultSelected(result) },
                        modifier = Modifier.testTag(BookEditTags.searchResult(index))
                    ) {
                        Text("${result.title} — ${result.author}")
                    }
                }
            }
        }

        SearchState.Loading -> Text(
            "Searching…",
            modifier = Modifier.testTag(BookEditTags.SEARCH_STATUS)
        )

        SearchState.Unavailable -> Text(
            "Search unavailable. You can still enter the details manually.",
            modifier = Modifier.testTag(BookEditTags.SEARCH_STATUS)
        )

        SearchState.Idle -> Unit
    }
}

@Composable
private fun ErrorText(field: BookEditField, message: String) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.testTag(BookEditTags.error(field))
    )
}

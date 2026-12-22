package com.librosleidos.ui.movieedit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.ui.components.EntryDateField
import com.librosleidos.ui.components.EntryDateFieldTags
import com.librosleidos.ui.components.MoviePosterImage
import com.librosleidos.ui.components.RatingSlider
import com.librosleidos.ui.components.RatingSliderTestTags
import java.time.LocalDate

/** The year field takes digits only (spec movie-entry "Movie Entry Accessibility and Tags"). */
internal val YearKeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)

/**
 * Stateless movie form (movies-section design D13); [MovieEditRoute] binds
 * [MovieEditViewModel] to it. Spec: movie-entry "Add Movie Manually",
 * "Choose Date Watched", "Edit Existing Movie", "Movie Entry Accessibility and
 * Tags", "Movie Metadata Lookup" (add screen only). [today] bounds the date picker.
 *
 * want-to-read (design D12, D13; spec movie-entry "Movie Status", "Move a
 * Movie Back to Want to Watch", "Movie Status Tags"): the "Status" control
 * shows only when [MovieEditUiState.statusEditable]; "Want to watch" hides the
 * date watched, rating and comment and keeps title, director, year, poster and
 * the lookup.
 */
@Suppress("LongParameterList")
@Composable
fun MovieEditScreen(
    state: MovieEditUiState,
    onTitleChanged: (String) -> Unit,
    onDirectorChanged: (String) -> Unit,
    onYearChanged: (String) -> Unit,
    onDateWatchedChanged: (LocalDate) -> Unit,
    onRatingChanged: (Int?) -> Unit,
    onReviewChanged: (String) -> Unit,
    onSaveRequested: () -> Unit,
    onCancelRequested: () -> Unit,
    modifier: Modifier = Modifier,
    onPosterCleared: () -> Unit = {},
    onSearchQueryChanged: (String) -> Unit = {},
    onSearchRequested: () -> Unit = {},
    onResultSelected: (MovieMetadata) -> Unit = {},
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
        if (state.searchEnabled) {
            MovieSearchSection(state, onSearchQueryChanged, onSearchRequested, onResultSelected)
        }

        OutlinedTextField(
            value = state.title,
            onValueChange = onTitleChanged,
            modifier = Modifier.fillMaxWidth().testTag(MovieEditTags.TITLE_FIELD),
            label = { Text("Title") }
        )
        ErrorText(state, MovieEditField.TITLE)

        OutlinedTextField(
            value = state.director,
            onValueChange = onDirectorChanged,
            modifier = Modifier.fillMaxWidth().testTag(MovieEditTags.DIRECTOR_FIELD),
            label = { Text("Director") }
        )

        OutlinedTextField(
            value = state.year,
            onValueChange = onYearChanged,
            modifier = Modifier.fillMaxWidth().testTag(MovieEditTags.YEAR_FIELD),
            label = { Text("Year") },
            keyboardOptions = YearKeyboardOptions,
            singleLine = true
        )
        ErrorText(state, MovieEditField.YEAR)

        if (state.statusEditable) StatusChoice(state.status, onStatusChanged)
        ErrorText(state, MovieEditField.STATUS)
        if (state.statusWarningShown) {
            Text(
                "Saving as want to watch removes the date watched, the rating and the comment.",
                modifier = Modifier.testTag(MovieEditTags.STATUS_WARNING)
            )
        }

        if (state.status == EntryStatus.FINISHED) {
            WatchedFields(state, today, onDateWatchedChanged, onRatingChanged, onReviewChanged)
        }

        state.posterUrl?.let { PosterPreview(state.title, it, onPosterCleared) }

        Row {
            TextButton(
                onClick = onCancelRequested,
                modifier = Modifier.padding(end = 8.dp).testTag(MovieEditTags.CANCEL_BUTTON)
            ) { Text("Cancel") }
            Button(
                onClick = onSaveRequested,
                enabled = !state.isSaving,
                modifier = Modifier.testTag(MovieEditTags.SAVE_BUTTON)
            ) { Text("Save") }
        }
    }
}

/** The "Status" single choice: "Watched" / "Want to watch", each announcing its selected state. */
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
    StatusOption(EntryStatus.FINISHED, "Watched", MovieEditTags.STATUS_FINISHED),
    StatusOption(EntryStatus.WISHLIST, "Want to watch", MovieEditTags.STATUS_WISHLIST)
)

/** Date watched, rating and comment: shown only while "Watched" is selected (spec S4). */
@Composable
private fun WatchedFields(
    state: MovieEditUiState,
    today: LocalDate,
    onDateWatchedChanged: (LocalDate) -> Unit,
    onRatingChanged: (Int?) -> Unit,
    onReviewChanged: (String) -> Unit
) {
    Column {
        EntryDateField(
            date = state.dateWatched ?: today,
            today = today,
            label = "Date watched",
            actionLabel = "Choose date watched",
            tags = DateWatchedTags,
            onDateChanged = onDateWatchedChanged
        )
        ErrorText(state, MovieEditField.DATE_WATCHED)

        RatingSlider(
            value = state.rating,
            onValueChange = onRatingChanged,
            modifier = Modifier.fillMaxWidth(),
            testTags = EditRatingTags
        )
        ErrorText(state, MovieEditField.RATING)

        OutlinedTextField(
            value = state.review,
            onValueChange = onReviewChanged,
            modifier = Modifier.fillMaxWidth().testTag(MovieEditTags.REVIEW_FIELD),
            label = { Text("Comment") }
        )
    }
}

/** The stored poster, announced "<title> poster", with its "Remove poster" action. */
@Composable
private fun PosterPreview(title: String, posterUrl: String, onCleared: () -> Unit) {
    Column {
        MoviePosterImage(
            posterUrl = posterUrl,
            contentDescription = "${title.ifBlank { "Movie" }} poster",
            modifier = Modifier.padding(top = 8.dp).size(PosterWidth, PosterHeight)
                .testTag(MovieEditTags.POSTER)
        )
        TextButton(
            onClick = onCleared,
            modifier = Modifier.testTag(MovieEditTags.POSTER_CLEAR_BUTTON)
        ) { Text("Remove poster") }
    }
}

private val PosterWidth = 92.dp
private val PosterHeight = 138.dp

private val EditRatingTags = RatingSliderTestTags(
    slider = MovieEditTags.RATING_SLIDER,
    readout = MovieEditTags.RATING_READOUT,
    clear = MovieEditTags.RATING_CLEAR_BUTTON
)

private val DateWatchedTags = EntryDateFieldTags(
    field = MovieEditTags.DATE_FIELD,
    dialog = MovieEditTags.DATE_DIALOG,
    confirm = MovieEditTags.DATE_CONFIRM_BUTTON
)

@Composable
private fun NotFoundContent(onBackRequested: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text(
            "This movie could not be found.",
            modifier = Modifier.testTag(MovieEditTags.NOT_FOUND)
        )
        TextButton(
            onClick = onBackRequested,
            modifier = Modifier.testTag(MovieEditTags.NOT_FOUND_BACK_BUTTON)
        ) { Text("Back") }
    }
}

@Composable
private fun ErrorText(state: MovieEditUiState, field: MovieEditField) {
    val message = state.fieldErrors[field] ?: return
    Text(
        text = message,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.testTag(MovieEditTags.error(field))
    )
}

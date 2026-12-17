package com.librosleidos.ui.movieedit

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.ui.components.MoviePosterImage
import com.librosleidos.ui.components.RatingSlider
import com.librosleidos.ui.components.RatingSliderTestTags
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The year field takes digits only (spec movie-entry "Movie Entry Accessibility and Tags"). */
internal val YearKeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)

/**
 * Stateless movie form (movies-section design D13); [MovieEditRoute] binds
 * [MovieEditViewModel] to it. Spec: movie-entry "Add Movie Manually",
 * "Choose Date Watched", "Edit Existing Movie", "Movie Entry Accessibility and
 * Tags", "Movie Metadata Lookup" (add screen only). [today] bounds the date picker.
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

        DateWatchedField(state.dateWatched, today, onDateWatchedChanged)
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

/** Days after [today] cannot be picked; the picker works in UTC midnights. */
@OptIn(ExperimentalMaterial3Api::class)
internal fun notAfter(today: LocalDate): SelectableDates = object : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis.toUtcDate() <= today

    override fun isSelectableYear(year: Int): Boolean = year <= today.year
}

private fun Long.toUtcDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun LocalDate.toUtcMillis(): Long = atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

/** Read-only date field; tapping it or its icon opens the picker (spec "Choose Date Watched"). */
@Composable
private fun DateWatchedField(
    date: LocalDate,
    today: LocalDate,
    onDateWatchedChanged: (LocalDate) -> Unit
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val interactions = remember { MutableInteractionSource() }
    LaunchedEffect(interactions) {
        interactions.interactions.collect { if (it is PressInteraction.Release) picking = true }
    }
    OutlinedTextField(
        value = date.toString(),
        onValueChange = {},
        readOnly = true,
        interactionSource = interactions,
        modifier = Modifier.fillMaxWidth().testTag(MovieEditTags.DATE_FIELD),
        label = { Text("Date watched") },
        trailingIcon = {
            IconButton(
                onClick = { picking = true },
                modifier = Modifier.semantics { contentDescription = "Choose date watched" }
            ) { Text("\uD83D\uDCC5", modifier = Modifier.clearAndSetSemantics {}) }
        }
    )
    if (picking) {
        DatePickerContent(
            date = date,
            today = today,
            onConfirm = {
                picking = false
                onDateWatchedChanged(it)
            },
            onDismiss = { picking = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerContent(
    date: LocalDate,
    today: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = date.toUtcMillis(),
        selectableDates = notAfter(today)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(MovieEditTags.DATE_DIALOG),
        confirmButton = {
            TextButton(
                onClick = { onConfirm(pickerState.selectedDateMillis?.toUtcDate() ?: date) },
                modifier = Modifier.testTag(MovieEditTags.DATE_CONFIRM_BUTTON)
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    ) { DatePicker(state = pickerState) }
}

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

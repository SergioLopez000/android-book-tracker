package com.librosleidos.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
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
import com.librosleidos.ui.e2eRoot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Days after [today] cannot be picked; the picker works in UTC midnights. */
@OptIn(ExperimentalMaterial3Api::class)
internal fun notAfter(today: LocalDate): SelectableDates = object : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis.toUtcDate() <= today

    override fun isSelectableYear(year: Int): Boolean = year <= today.year
}

private fun Long.toUtcDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun LocalDate.toUtcMillis(): Long = atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

/**
 * Read-only date field shown as yyyy-MM-dd; tapping it or its icon (announced
 * [actionLabel]) opens a picker preset to [date] where days after [today] are
 * not selectable. OK reports the picked day; Close keeps [date].
 */
@Suppress("LongParameterList")
@Composable
fun EntryDateField(
    date: LocalDate,
    today: LocalDate,
    label: String,
    actionLabel: String,
    tags: EntryDateFieldTags,
    onDateChanged: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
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
        modifier = modifier.fillMaxWidth().testTag(tags.field),
        label = { Text(label) },
        trailingIcon = {
            IconButton(
                onClick = { picking = true },
                modifier = Modifier.semantics { contentDescription = actionLabel }
            ) { Text("\uD83D\uDCC5", modifier = Modifier.clearAndSetSemantics {}) }
        }
    )
    if (picking) {
        DatePickerContent(
            date = date,
            today = today,
            tags = tags,
            onConfirm = {
                picking = false
                onDateChanged(it)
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
    tags: EntryDateFieldTags,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = date.toUtcMillis(),
        selectableDates = notAfter(today)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.e2eRoot().testTag(tags.dialog),
        confirmButton = {
            TextButton(
                onClick = { onConfirm(pickerState.selectedDateMillis?.toUtcDate() ?: date) },
                modifier = Modifier.testTag(tags.confirm)
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    ) { DatePicker(state = pickerState) }
}

package com.librosleidos.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val YEAR_WIDTH = 56.dp
private val COUNT_WIDTH = 56.dp
private val BAR_HEIGHT = 16.dp

/**
 * Reading-stats tasks 3.1 / 3.2 (design D3, D4, D8, D9): one section's
 * Statistics screen. A row per year (year, proportional bar, count) read by
 * TalkBack as one label; a visible "Back" button at the bottom.
 */
@Composable
fun StatsScreen(
    state: StatsUiState,
    copy: StatsCopy,
    tags: StatsTags,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center).testTag(tags.loading)
                )

                state.isEmpty -> Text(
                    text = copy.emptyMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.align(Alignment.Center).testTag(tags.emptyState)
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag(tags.list),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.rows, key = { it.year }) { StatsRowItem(it, copy, tags) }
                }
            }
        }
        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag(tags.backButton)
        ) { Text("Back") }
    }
}

@Composable
private fun StatsRowItem(row: StatsRow, copy: StatsCopy, tags: StatsTags) {
    val label = statsLabel(copy, row.year, row.count)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                testTag = tags.row(row.year)
                contentDescription = label
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = row.year.toString(), modifier = Modifier.width(YEAR_WIDTH))
        Box(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(row.fraction)
                    .height(BAR_HEIGHT)
                    .background(MaterialTheme.colorScheme.primary)
                    .clearAndSetSemantics { testTag = tags.bar(row.year) }
            )
        }
        Text(
            text = row.count.toString(),
            textAlign = TextAlign.End,
            modifier = Modifier.width(COUNT_WIDTH).testTag(tags.count(row.year))
        )
    }
}

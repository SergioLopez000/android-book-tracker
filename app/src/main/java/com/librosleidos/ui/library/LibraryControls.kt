package com.librosleidos.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.ui.components.lineColor
import com.librosleidos.ui.components.ratingBand
import com.librosleidos.ui.theme.LocalRatingColors

/*
 * The library controls shared by the book and movie libraries (movies-section
 * design D14), extracted unchanged from `BookListScreen`: the date-range row,
 * the "Sort by" and "Minimum rating" chips, the count line and the
 * loading/empty messages. [LibraryCopy] carries the texts, [LibraryTags] the
 * screen's tag prefix.
 */

/** Last Month / Last Year / All Time; the selected option is disabled. */
@Composable
fun DateRangeRow(
    selected: DateRangeFilter,
    onSelected: (DateRangeFilter) -> Unit,
    copy: LibraryCopy,
    tags: LibraryTags,
    modifier: Modifier = Modifier
) {
    val groupLabel = copy.dateGroupLabel
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .then(
                if (groupLabel == null) {
                    Modifier
                } else {
                    Modifier.semantics { contentDescription = groupLabel }
                }
            ),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        DateRangeFilter.entries.forEach { filter ->
            val label = when (filter) {
                DateRangeFilter.LAST_MONTH -> "Last Month"
                DateRangeFilter.LAST_YEAR -> "Last Year"
                DateRangeFilter.ALL_TIME -> "All Time"
            }
            TextButton(
                onClick = { onSelected(filter) },
                enabled = selected != filter,
                modifier = Modifier.testTag(tags.filter(filter))
            ) {
                Text(text = label)
            }
        }
    }
}

private fun BookSort.label(): String = when (this) {
    BookSort.DATE_FINISHED_DESC -> "Date"
    BookSort.RATING_DESC -> "Rating"
}

/**
 * Single-select "Sort by" row, label inline to stay compact (issue #181).
 * Neutral chip colors; the selected chip gains a check icon and `FilterChip`
 * announces its selected state.
 */
@Composable
fun SortChips(
    selected: BookSort,
    onSelected: (BookSort) -> Unit,
    tags: LibraryTags,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "Sort by", style = MaterialTheme.typography.labelLarge)
        BookSort.entries.forEach { sort ->
            val isSelected = sort == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelected(sort) },
                label = { Text(sort.label()) },
                leadingIcon = if (isSelected) {
                    { Icon(imageVector = CheckIcon, contentDescription = null) }
                } else {
                    null
                },
                modifier = Modifier.testTag(tags.sort(sort))
            )
        }
    }
}

/** Visible chip label; the count line reuses it ("rated 5+"). */
private fun MinRatingFilter.label(): String = when (this) {
    MinRatingFilter.ALL -> "All"
    MinRatingFilter.FIVE_PLUS -> "5+"
    MinRatingFilter.EIGHT_PLUS -> "8+"
}

/** The "Minimum rating" group: All, 5+, 8+ (rating scale D11/D12). */
@Composable
fun MinRatingChips(
    selected: MinRatingFilter,
    onSelected: (MinRatingFilter) -> Unit,
    tags: LibraryTags,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(text = "Minimum rating", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MinRatingFilter.entries.forEach { filter ->
                MinRatingChip(
                    filter = filter,
                    isSelected = filter == selected,
                    onClick = { onSelected(filter) },
                    tag = tags.minRating(filter)
                )
            }
        }
    }
}

/**
 * One single-select chip. Selection is never color-only: the selected chip
 * gains a check icon and `FilterChip` exposes its selected state to TalkBack.
 * 5+ and 8+ take their band's line color as border and its fill when selected.
 */
@Composable
private fun MinRatingChip(
    filter: MinRatingFilter,
    isSelected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val colors = LocalRatingColors.current
    val band = filter.minimum?.let(::ratingBand)
    val line = band?.let { colors.lineColor(it) }
    val (fill, onFill) = when (filter) {
        MinRatingFilter.ALL -> null to null
        MinRatingFilter.FIVE_PLUS -> colors.midContainer to colors.onMidContainer
        MinRatingFilter.EIGHT_PLUS -> colors.high to colors.onHigh
    }
    val defaultColors = FilterChipDefaults.filterChipColors()
    val defaultBorder = FilterChipDefaults.filterChipBorder(enabled = true, selected = isSelected)
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(filter.label()) },
        leadingIcon = if (isSelected) {
            { Icon(imageVector = CheckIcon, contentDescription = null) }
        } else {
            null
        },
        colors = if (fill == null || onFill == null) {
            defaultColors
        } else {
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = fill,
                selectedLabelColor = onFill,
                selectedLeadingIconColor = onFill
            )
        },
        border = if (line == null) {
            defaultBorder
        } else {
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = isSelected,
                borderColor = line,
                selectedBorderColor = line,
                selectedBorderWidth = 1.dp
            )
        },
        modifier = Modifier.testTag(tag)
    )
}

/**
 * "N of M movies rated 5+" (or 8+), "M movies" with All; while searching
 * "N of M movies [rated 5+ ]matching the search" (list search D9). The noun
 * is [LibraryCopy.singular] when [total] is 1. A polite live region.
 */
@Composable
fun CountLine(
    shown: Int,
    total: Int,
    minRating: MinRatingFilter,
    isSearchActive: Boolean,
    copy: LibraryCopy,
    tags: LibraryTags,
    modifier: Modifier = Modifier
) {
    val noun = if (total == 1) copy.singular else copy.plural
    val all = "$total $noun"
    val rated = when (minRating) {
        MinRatingFilter.ALL -> ""
        else -> " rated ${minRating.label()}"
    }
    val text = when {
        isSearchActive -> "$shown of $all$rated matching the search"
        minRating == MinRatingFilter.ALL -> all
        else -> "$shown of $all$rated"
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(tags.count)
    )
}

/**
 * The body of the library list, emitted into the screen's `LazyColumn` after
 * its header (S8) with the precedence: loading, then the search-empty message
 * (D9), then the filter-empty message (a minimum leaves nothing), then the
 * empty library, else [rows]. A message is one item, so it scrolls with the
 * controls above it.
 */
fun LazyListScope.libraryBody(
    isLoading: Boolean,
    isEmpty: Boolean,
    isSearchActive: Boolean,
    minRating: MinRatingFilter,
    copy: LibraryCopy,
    tags: LibraryTags,
    rows: LazyListScope.() -> Unit
) {
    val message: (@Composable () -> Unit)? = when {
        isLoading -> {
            { CircularProgressIndicator(modifier = Modifier.testTag(tags.loading)) }
        }

        isEmpty && isSearchActive -> {
            { MessageText(copy.searchEmpty, tags.searchEmpty) }
        }

        isEmpty && minRating != MinRatingFilter.ALL -> {
            { MessageText(copy.filterEmpty, tags.filterEmpty) }
        }

        isEmpty -> {
            { MessageText(copy.emptyLibrary, tags.emptyState) }
        }

        else -> null
    }
    if (message == null) {
        rows()
    } else {
        item(key = "library_message") {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) { message() }
        }
    }
}

@Composable
private fun MessageText(text: String, tag: String) {
    Text(text = text, modifier = Modifier.padding(horizontal = 16.dp).testTag(tag))
}

/** Material "done" check mark (24dp), drawn locally: the app has no icons dependency. */
private val CheckIcon: ImageVector = ImageVector.Builder(
    name = "Check",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).addPath(
    pathData = addPathNodes("M9,16.2L4.8,12l-1.4,1.4L9,19 21,7l-1.4,-1.4L9,16.2z"),
    fill = SolidColor(Color.Black)
).build()

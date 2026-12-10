package com.librosleidos.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.ui.components.BookCoverImage
import com.librosleidos.ui.components.RatingBadge
import com.librosleidos.ui.components.lineColor
import com.librosleidos.ui.components.ratingBand
import com.librosleidos.ui.e2eRoot
import com.librosleidos.ui.theme.LocalRatingColors

/**
 * Task 5.3 (design: container/presentational split). Stateless — the
 * container [BookListRoute] binds [BookListViewModel] to this composable.
 * Spec: "Books present", "Empty library", "Delete confirmed",
 * "Delete cancelled".
 *
 * [onAddRequested] and [onBookClicked] (task 7.2: list<->add<->edit
 * navigation) default to no-ops — pure event forwarding with no branching
 * logic, TDD-exempt scaffold, same as [BookListRoute]. `MainActivity`'s
 * NavHost supplies the real navigation callbacks.
 *
 * Rating scale D11/D12: a "Minimum rating" chip row (All, 5+, 8+) under the
 * date-range row, a count line announced as a polite live region, and a
 * filter-empty message when a minimum leaves no book. Spec: "Filter by
 * Minimum Rating".
 *
 * Issue #181: a compact "Sort by" chip row (Date, Rating) above the
 * minimum-rating row drives [onSortSelected]. Spec: "Sort Book List".
 *
 * List search D9: while [BookListUiState.isSearchActive] the count line
 * gains "matching the search" and an empty result shows "No books match
 * your search." before the filter-empty and empty-library messages.
 * Spec: "Search the Library".
 */
@Composable
fun BookListScreen(
    state: BookListUiState,
    onSortSelected: (BookSort) -> Unit,
    onMinRatingSelected: (MinRatingFilter) -> Unit,
    onDeleteRequested: (String) -> Unit,
    onDeleteConfirmed: () -> Unit,
    onDeleteCancelled: () -> Unit,
    modifier: Modifier = Modifier,
    onDateRangeSelected: (DateRangeFilter) -> Unit = {},
    onAddRequested: () -> Unit = {},
    onBookClicked: (String) -> Unit = {}
) {
    Column(modifier = modifier.fillMaxSize()) {
        TextButton(
            onClick = onAddRequested,
            modifier = Modifier.testTag(BookListTags.ADD_BUTTON)
        ) { Text("Add book") }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            DateRangeFilter.values().forEach { filter ->
                val label = when (filter) {
                    DateRangeFilter.LAST_MONTH -> "Last Month"
                    DateRangeFilter.LAST_YEAR -> "Last Year"
                    DateRangeFilter.ALL_TIME -> "All Time"
                }
                TextButton(
                    onClick = { onDateRangeSelected(filter) },
                    enabled = state.dateRange != filter,
                    modifier = Modifier.testTag(BookListTags.filter(filter))
                ) {
                    Text(text = label)
                }
            }
        }

        SortChips(selected = state.sort, onSelected = onSortSelected)

        MinRatingChips(selected = state.minRating, onSelected = onMinRatingSelected)

        if (!state.isLoading) {
            CountLine(state)
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.isLoading -> CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag(BookListTags.LOADING)
                )

                state.isEmpty && state.isSearchActive -> Text(
                    text = "No books match your search.",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 16.dp)
                        .testTag(BookListTags.SEARCH_EMPTY)
                )

                state.isEmpty && state.minRating != MinRatingFilter.ALL -> Text(
                    text = "No books match this minimum rating. " +
                        "Choose All to see your whole library.",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 16.dp)
                        .testTag(BookListTags.FILTER_EMPTY)
                )

                state.isEmpty -> Text(
                    text = "No books yet. Add one to get started.",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag(BookListTags.EMPTY_STATE)
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag(BookListTags.LIST)
                ) {
                    items(items = state.books, key = { it.id }) { book ->
                        BookListItem(
                            book = book,
                            onRemoveRequested = onDeleteRequested,
                            onClicked = onBookClicked
                        )
                    }
                }
            }
        }
    }

    val pendingId = state.pendingDeleteId
    if (pendingId != null) {
        val pendingBook = state.books.find { it.id == pendingId }
        AlertDialog(
            onDismissRequest = onDeleteCancelled,
            modifier = Modifier.e2eRoot().testTag(BookListTags.DELETE_DIALOG),
            title = { Text("Delete book?") },
            text = {
                Text(
                    "Remove \"${pendingBook?.title.orEmpty()}\" from your library? " +
                        "This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onDeleteConfirmed,
                    modifier = Modifier.testTag(BookListTags.DELETE_CONFIRM_BUTTON)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = onDeleteCancelled,
                    modifier = Modifier.testTag(BookListTags.DELETE_CANCEL_BUTTON)
                ) { Text("Cancel") }
            }
        )
    }
}

/** Visible chip label; the count line reuses it ("rated 5+"). */
private fun MinRatingFilter.label(): String = when (this) {
    MinRatingFilter.ALL -> "All"
    MinRatingFilter.FIVE_PLUS -> "5+"
    MinRatingFilter.EIGHT_PLUS -> "8+"
}

@Composable
private fun MinRatingChips(selected: MinRatingFilter, onSelected: (MinRatingFilter) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(text = "Minimum rating", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MinRatingFilter.entries.forEach { filter ->
                MinRatingChip(
                    filter = filter,
                    isSelected = filter == selected,
                    onClick = { onSelected(filter) }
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
private fun MinRatingChip(filter: MinRatingFilter, isSelected: Boolean, onClick: () -> Unit) {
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
        modifier = Modifier.testTag(BookListTags.minRating(filter))
    )
}

private fun BookSort.label(): String = when (this) {
    BookSort.DATE_FINISHED_DESC -> "Date"
    BookSort.RATING_DESC -> "Rating"
}

/**
 * Single-select "Sort by" row, label inline to stay compact. Neutral chip
 * colors; like the rating chips, the selected chip gains a check icon and
 * `FilterChip` announces its selected state.
 */
@Composable
private fun SortChips(selected: BookSort, onSelected: (BookSort) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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
                modifier = Modifier.testTag(BookListTags.sort(sort))
            )
        }
    }
}

/** "book" for exactly one, "books" otherwise (including zero). */
private fun booksNoun(count: Int): String = if (count == 1) "book" else "books"

/**
 * "N of M books rated 5+" (or 8+), "M books" with All; while searching
 * "N of M books [rated 5+ ]matching the search" (D9). A polite live region.
 */
@Composable
private fun CountLine(state: BookListUiState) {
    val total = "${state.totalCount} ${booksNoun(state.totalCount)}"
    val rated = when (state.minRating) {
        MinRatingFilter.ALL -> ""
        else -> " rated ${state.minRating.label()}"
    }
    val text = when {
        state.isSearchActive -> "${state.books.size} of $total$rated matching the search"
        state.minRating == MinRatingFilter.ALL -> total
        else -> "${state.books.size} of $total$rated"
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag(BookListTags.COUNT)
    )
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

@Composable
private fun BookListItem(
    book: Book,
    onRemoveRequested: (String) -> Unit,
    onClicked: (String) -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(BookListTags.item(book.id))
            .clickable { onClicked(book.id) }
            .padding(16.dp)
    ) {
        BookCoverImage(
            coverUrl = book.coverUrl,
            contentDescription = "${book.title} cover",
            modifier = Modifier.size(64.dp)
        )
        Text(text = book.title)
        Text(text = book.author)
        RatingBadge(
            rating = book.rating?.value,
            modifier = Modifier.testTag(BookListTags.ratingBadge(book.id))
        )
        Text(text = "${book.dateFinished}")
        if (book.review.isNotBlank()) {
            Text(text = book.review)
        }
        TextButton(
            onClick = { onRemoveRequested(book.id) },
            modifier = Modifier.testTag(BookListTags.removeButton(book.id))
        ) { Text("Remove") }
    }
}

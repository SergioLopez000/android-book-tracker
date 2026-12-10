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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.ui.components.BookCoverImage
import com.librosleidos.ui.components.RatingBadge
import com.librosleidos.ui.e2eRoot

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
 */
@Composable
fun BookListScreen(
    state: BookListUiState,
    onSortSelected: (BookSort) -> Unit,
    onMinRatingSelected: (Int?) -> Unit,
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

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.isLoading -> CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag(BookListTags.LOADING)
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

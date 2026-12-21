package com.librosleidos.ui.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.ui.components.BookCoverImage
import com.librosleidos.ui.components.RatingBadge
import com.librosleidos.ui.e2eRoot
import com.librosleidos.ui.library.CountLine
import com.librosleidos.ui.library.DateRangeRow
import com.librosleidos.ui.library.LibraryCopy
import com.librosleidos.ui.library.LibraryTabLabels
import com.librosleidos.ui.library.LibraryTabs
import com.librosleidos.ui.library.LibraryTags
import com.librosleidos.ui.library.MinRatingChips
import com.librosleidos.ui.library.SortChips
import com.librosleidos.ui.library.libraryBody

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
 *
 * S8: the add action, controls and count line are the first item of the
 * list, so they scroll away with it and small phones keep the rows.
 *
 * Movies-section D14: the controls, count line and messages are the shared
 * `ui/library` ones, fed the book copy and the `book_list` tags.
 *
 * want-to-read D10, D13: "Read" / "Want to read" tabs are fixed above the
 * list and report [onTabSelected]; the Read tab is unchanged. The Want to
 * read tab keeps "Add book" and the count line, hides the date-range, sort
 * and minimum-rating controls (their selections stay in [state] for Read),
 * and its rows show cover, title, author, "Mark as read" ([onMarkFinished])
 * and "Remove", with no badge and no date.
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
    onBookClicked: (String) -> Unit = {},
    onTabSelected: (EntryStatus) -> Unit = {},
    onMarkFinished: (String) -> Unit = {}
) {
    val isWishlist = state.status == EntryStatus.WISHLIST
    // The wishlist has no rating: the Read tab's minimum must not pick its messages.
    val minRating = if (isWishlist) MinRatingFilter.ALL else state.minRating
    val copy = if (isWishlist) WishlistLibraryCopy else BookLibraryCopy
    Column(modifier = modifier.fillMaxSize()) {
        LibraryTabs(
            selected = state.status,
            onSelected = onTabSelected,
            labels = BookTabLabels,
            tags = BookLibraryTags
        )
        LazyColumn(modifier = Modifier.weight(1f).testTag(BookListTags.LIST)) {
            item(key = "library_header") {
                Column {
                    TextButton(
                        onClick = onAddRequested,
                        modifier = Modifier.testTag(BookListTags.ADD_BUTTON)
                    ) { Text("Add book") }

                    if (!isWishlist) {
                        ReadControls(
                            state = state,
                            onDateRangeSelected = onDateRangeSelected,
                            onSortSelected = onSortSelected,
                            onMinRatingSelected = onMinRatingSelected
                        )
                    }

                    if (!state.isLoading) {
                        CountLine(
                            shown = state.books.size,
                            total = state.totalCount,
                            minRating = minRating,
                            isSearchActive = state.isSearchActive,
                            copy = copy,
                            tags = BookLibraryTags
                        )
                    }
                }
            }

            libraryBody(
                isLoading = state.isLoading,
                isEmpty = state.isEmpty,
                isSearchActive = state.isSearchActive,
                minRating = minRating,
                copy = copy,
                tags = BookLibraryTags
            ) {
                items(items = state.books, key = { it.id }) { book ->
                    if (isWishlist) {
                        WishlistBookItem(
                            book = book,
                            onMarkFinished = onMarkFinished,
                            onRemoveRequested = onDeleteRequested,
                            onClicked = onBookClicked
                        )
                    } else {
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

/** The book library's texts (no date group label: unchanged, design D14). */
private val BookLibraryCopy = LibraryCopy(
    singular = "book",
    plural = "books",
    emptyLibrary = "No books yet. Add one to get started.",
    filterEmpty = "No books match this minimum rating. Choose All to see your whole library.",
    searchEmpty = "No books match your search."
)

/** The Want to read tab's texts: only the empty message differs (want-to-read D13). */
private val WishlistLibraryCopy = BookLibraryCopy.copy(
    emptyLibrary = "Nothing in Want to read yet. Add a book you plan to read."
)

/** The book tab labels confirmed by the user (S14). */
private val BookTabLabels = LibraryTabLabels(finished = "Read", wishlist = "Want to read")

/** Builds exactly the [BookListTags] values. */
private val BookLibraryTags = LibraryTags("book_list")

/** The Read tab's date-range, sort and minimum-rating controls, unchanged. */
@Composable
private fun ReadControls(
    state: BookListUiState,
    onDateRangeSelected: (DateRangeFilter) -> Unit,
    onSortSelected: (BookSort) -> Unit,
    onMinRatingSelected: (MinRatingFilter) -> Unit
) {
    DateRangeRow(
        selected = state.dateRange,
        onSelected = onDateRangeSelected,
        copy = BookLibraryCopy,
        tags = BookLibraryTags
    )

    SortChips(
        selected = state.sort,
        onSelected = onSortSelected,
        tags = BookLibraryTags
    )

    MinRatingChips(
        selected = state.minRating,
        onSelected = onMinRatingSelected,
        tags = BookLibraryTags
    )
}

/**
 * A Want to read row (want-to-read D13): cover, title, author, "Mark as read"
 * and "Remove"; no rating badge and no date (the date added only orders).
 */
@Composable
private fun WishlistBookItem(
    book: Book,
    onMarkFinished: (String) -> Unit,
    onRemoveRequested: (String) -> Unit,
    onClicked: (String) -> Unit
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
        Row {
            TextButton(
                onClick = { onMarkFinished(book.id) },
                modifier = Modifier.testTag(BookListTags.markFinishedButton(book.id))
            ) { Text("Mark as read") }
            TextButton(
                onClick = { onRemoveRequested(book.id) },
                modifier = Modifier.testTag(BookListTags.removeButton(book.id))
            ) { Text("Remove") }
        }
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
        book.dateFinished?.let { Text(text = "$it") }
        if (book.review.isNotBlank()) {
            Text(text = book.review)
        }
        TextButton(
            onClick = { onRemoveRequested(book.id) },
            modifier = Modifier.testTag(BookListTags.removeButton(book.id))
        ) { Text("Remove") }
    }
}

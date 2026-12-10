package com.librosleidos.ui.lists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librosleidos.ui.components.RatingBadge
import com.librosleidos.ui.e2eRoot

/**
 * Stateless list detail (container/presentational split); [ListDetailRoute] binds [ListDetailViewModel].
 * While [ListDetailUiState.isSearchActive] and nothing matches, "No books match your search." replaces the
 * book rows; the name, members and actions stay (spec "Search a List's Books", design D10).
 */
@Composable
fun ListDetailScreen(
    state: ListDetailUiState,
    onAddBook: () -> Unit,
    onBookClicked: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onCopyRequested: () -> Unit,
    onCopyDismissed: () -> Unit,
    onCopyBook: (String) -> Unit,
    modifier: Modifier = Modifier,
    onInviteRequested: () -> Unit = {}
) {
    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item { Text(text = state.name, style = MaterialTheme.typography.headlineSmall) }
        state.message?.let {
            item {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(ListsTags.MESSAGE)
                )
            }
        }
        item { Text(text = "Members", style = MaterialTheme.typography.titleMedium) }
        items(items = state.members, key = { "member_${it.uid}" }) { member ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (member.uid ==
                        state.selfUid
                    ) {
                        "${member.displayName} (you)"
                    } else {
                        member.displayName
                    }
                )
                TextButton(
                    onClick = { onRemoveMember(member.uid) },
                    modifier = Modifier.testTag(ListsTags.removeMember(member.uid))
                ) { Text(if (member.uid == state.selfUid) "Leave" else "Remove") }
            }
        }
        item {
            Row {
                TextButton(
                    onClick = onAddBook,
                    modifier = Modifier.testTag(ListsTags.ADD_BOOK_BUTTON)
                ) {
                    Text("Add book")
                }
                TextButton(
                    onClick = onCopyRequested,
                    modifier = Modifier.testTag(ListsTags.COPY_BUTTON)
                ) {
                    Text("Copy from my books")
                }
                TextButton(
                    onClick = onInviteRequested,
                    modifier = Modifier.testTag(ListsTags.INVITE_BUTTON)
                ) {
                    Text("Invite")
                }
            }
        }
        if (state.isSearchActive && state.books.isEmpty()) {
            item {
                Text(
                    text = "No books match your search.",
                    modifier = Modifier.testTag(ListsTags.SEARCH_EMPTY).padding(vertical = 8.dp)
                )
            }
        }
        items(items = state.books, key = { "book_${it.id}" }) { book ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ListsTags.book(book.id))
                    .clickable { onBookClicked(book.id) }
                    .padding(vertical = 8.dp)
            ) {
                Text(text = book.title)
                Text(text = book.author)
                RatingBadge(
                    rating = book.rating?.value,
                    modifier = Modifier.testTag(ListsTags.bookRating(book.id))
                )
            }
        }
    }

    if (state.showCopyPicker) {
        AlertDialog(
            onDismissRequest = onCopyDismissed,
            modifier = Modifier.e2eRoot().testTag(ListsTags.COPY_DIALOG),
            title = { Text("Copy a book into this list") },
            text = {
                if (state.personalBooks.isEmpty()) {
                    Text("You have no books to copy.")
                } else {
                    LazyColumn {
                        items(items = state.personalBooks, key = { it.id }) { book ->
                            Text(
                                text = "${book.title} - ${book.author}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(ListsTags.copyItem(book.id))
                                    .clickable { onCopyBook(book.id) }
                                    .padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onCopyDismissed) { Text("Close") } }
        )
    }
}

package com.librosleidos.ui.lists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.ui.components.RatingBadge
import com.librosleidos.ui.e2eRoot

/** The book list detail with today's signature; [ListDetailRoute] binds it. */
@Composable
fun ListDetailScreen(
    state: ListDetailUiState<Book>,
    onAddBook: () -> Unit,
    onBookClicked: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onCopyRequested: () -> Unit,
    onCopyDismissed: () -> Unit,
    onCopyBook: (String) -> Unit,
    modifier: Modifier = Modifier,
    onInviteRequested: () -> Unit = {}
) {
    ListDetailScreen(
        state = state,
        copy = BookListDetailCopy,
        row = { book ->
            Text(text = book.title)
            Text(text = book.author)
            RatingBadge(
                rating = book.rating?.value,
                modifier = Modifier.testTag(ListsTags.bookRating(book.id))
            )
        },
        onAdd = onAddBook,
        onEntryClicked = onBookClicked,
        onRemoveMember = onRemoveMember,
        onCopyRequested = onCopyRequested,
        onCopyDismissed = onCopyDismissed,
        onCopyEntry = onCopyBook,
        modifier = modifier,
        onInviteRequested = onInviteRequested
    )
}

/**
 * Stateless list detail (container/presentational split) over any [LoggedEntry]; [ListDetailRoute] binds
 * [ListDetailViewModel]. While [ListDetailUiState.isSearchActive] and nothing matches, [ListDetailCopy.searchEmpty]
 * replaces the rows; the name, members and actions stay (spec "Search a List's Books", design D10).
 */
@Suppress("LongParameterList")
@Composable
fun <T : LoggedEntry> ListDetailScreen(
    state: ListDetailUiState<T>,
    copy: ListDetailCopy<T>,
    row: @Composable ColumnScope.(T) -> Unit,
    onAdd: () -> Unit,
    onEntryClicked: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onCopyRequested: () -> Unit,
    onCopyDismissed: () -> Unit,
    onCopyEntry: (String) -> Unit,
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
                    onClick = onAdd,
                    modifier = Modifier.testTag(copy.addTag)
                ) {
                    Text(copy.addLabel)
                }
                TextButton(
                    onClick = onCopyRequested,
                    modifier = Modifier.testTag(ListsTags.COPY_BUTTON)
                ) {
                    Text(copy.copyLabel)
                }
                TextButton(
                    onClick = onInviteRequested,
                    modifier = Modifier.testTag(ListsTags.INVITE_BUTTON)
                ) {
                    Text("Invite")
                }
            }
        }
        if (state.isSearchActive && state.entries.isEmpty()) {
            item {
                Text(
                    text = copy.searchEmpty,
                    modifier = Modifier.testTag(ListsTags.SEARCH_EMPTY).padding(vertical = 8.dp)
                )
            }
        }
        items(items = state.entries, key = { "entry_${it.id}" }) { entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(copy.entryTag(entry.id))
                    .clickable { onEntryClicked(entry.id) }
                    .padding(vertical = 8.dp)
            ) { row(entry) }
        }
    }

    if (state.showCopyPicker) {
        AlertDialog(
            onDismissRequest = onCopyDismissed,
            modifier = Modifier.e2eRoot().testTag(ListsTags.COPY_DIALOG),
            title = { Text(copy.copyDialogTitle) },
            text = {
                if (state.personalEntries.isEmpty()) {
                    Text(copy.nothingToCopy)
                } else {
                    LazyColumn {
                        items(items = state.personalEntries, key = { it.id }) { entry ->
                            Text(
                                text = copy.copyLine(entry),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(ListsTags.copyItem(entry.id))
                                    .clickable { onCopyEntry(entry.id) }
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

package com.librosleidos.ui.lists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.SharedList
import com.librosleidos.ui.e2eRoot

/** Stateless lists screen (container/presentational split); [ListsRoute] binds [ListsViewModel] to it. */
@Suppress("LongParameterList")
@Composable
fun ListsScreen(
    state: ListsUiState,
    onOpen: (String) -> Unit,
    onCreateRequested: () -> Unit,
    onCreateDismissed: () -> Unit,
    onCreateConfirmed: (String) -> Unit,
    onDeleteRequested: (String) -> Unit,
    onDeleteConfirmed: () -> Unit,
    onDeleteCancelled: () -> Unit,
    modifier: Modifier = Modifier,
    onJoinRequested: () -> Unit = {},
    onCreateKindSelected: (ListKind) -> Unit = {}
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row {
            TextButton(
                onClick = onCreateRequested,
                modifier = Modifier.testTag(ListsTags.CREATE_BUTTON)
            ) {
                Text("New list")
            }
            TextButton(
                onClick = onJoinRequested,
                modifier = Modifier.testTag(ListsTags.JOIN_BUTTON)
            ) {
                Text("Join a list")
            }
        }
        state.message?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp).testTag(ListsTags.MESSAGE)
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )

                state.lists.isEmpty() -> Text(
                    text = "No lists yet. Create one to share books or movies.",
                    modifier = Modifier.align(Alignment.Center).testTag(ListsTags.EMPTY_STATE)
                )

                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    listSection(
                        tag = ListsTags.SECTION_BOOKS,
                        title = "Book lists",
                        emptyText = "No book lists yet.",
                        lists = state.lists.filter { it.kind == ListKind.BOOKS },
                        onOpen = onOpen,
                        onDeleteRequested = onDeleteRequested
                    )
                    listSection(
                        tag = ListsTags.SECTION_MOVIES,
                        title = "Movie lists",
                        emptyText = "No movie lists yet.",
                        lists = state.lists.filter { it.kind == ListKind.MOVIES },
                        onOpen = onOpen,
                        onDeleteRequested = onDeleteRequested
                    )
                }
            }
        }
    }

    if (state.showCreateDialog) {
        CreateListDialog(
            state.createError,
            state.createKind,
            onCreateKindSelected,
            onCreateDismissed,
            onCreateConfirmed
        )
    }
    if (state.pendingDeleteId != null) {
        val pending = state.lists.find { it.id == state.pendingDeleteId }
        AlertDialog(
            onDismissRequest = onDeleteCancelled,
            modifier = Modifier.e2eRoot().testTag(ListsTags.DELETE_DIALOG),
            title = { Text("Delete list?") },
            text = {
                Text(
                    "Delete \"${pending?.name.orEmpty()}\" for every member? " +
                        "Its books are removed too. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onDeleteConfirmed,
                    modifier = Modifier.testTag(ListsTags.DELETE_CONFIRM_BUTTON)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = onDeleteCancelled,
                    modifier = Modifier.testTag(ListsTags.DELETE_CANCEL_BUTTON)
                ) { Text("Cancel") }
            }
        )
    }
}

private fun LazyListScope.listSection(
    tag: String,
    title: String,
    emptyText: String,
    lists: List<SharedList>,
    onOpen: (String) -> Unit,
    onDeleteRequested: (String) -> Unit
) {
    item(key = tag) {
        Text(
            text = "$title · ${lists.size}",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { heading() }
                .testTag(tag)
        )
    }
    if (lists.isEmpty()) {
        item(key = "$tag-empty") {
            Text(
                text = emptyText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
    items(items = lists, key = { it.id }) { list ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(ListsTags.item(list.id))
                .clickable { onOpen(list.id) }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = list.name, style = MaterialTheme.typography.titleMedium)
            TextButton(
                onClick = { onDeleteRequested(list.id) },
                modifier = Modifier.testTag(ListsTags.deleteButton(list.id))
            ) { Text("Delete") }
        }
    }
}

@Composable
private fun KindRadio(label: String, tag: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text = label, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun CreateListDialog(
    error: String?,
    kind: ListKind,
    onKindSelected: (ListKind) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.e2eRoot().testTag(ListsTags.CREATE_DIALOG),
        title = { Text("New list") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.testTag(ListsTags.CREATE_NAME_FIELD)
                )
                Text(
                    text = "List of",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 12.dp)
                )
                Column(modifier = Modifier.selectableGroup()) {
                    KindRadio("Books", ListsTags.CREATE_KIND_BOOKS, kind == ListKind.BOOKS) {
                        onKindSelected(ListKind.BOOKS)
                    }
                    KindRadio("Movies", ListsTags.CREATE_KIND_MOVIES, kind == ListKind.MOVIES) {
                        onKindSelected(ListKind.MOVIES)
                    }
                }
                Text(
                    text = "The type cannot change later.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                modifier = Modifier.testTag(ListsTags.CREATE_CONFIRM_BUTTON)
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(ListsTags.CREATE_CANCEL_BUTTON)
            ) { Text("Cancel") }
        }
    )
}

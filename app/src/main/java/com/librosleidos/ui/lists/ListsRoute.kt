package com.librosleidos.ui.lists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/**
 * Binds [ListsViewModel] to the stateless [ListsScreen]; pure prop wiring. [onOpen] receives the
 * id of the tapped list and navigates to the list detail.
 */
@Composable
fun ListsRoute(
    viewModel: ListsViewModel,
    modifier: Modifier = Modifier,
    onOpen: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    ListsScreen(
        state = state,
        onOpen = onOpen,
        onCreateRequested = viewModel::onCreateRequested,
        onCreateDismissed = viewModel::onCreateDismissed,
        onCreateConfirmed = viewModel::onCreateConfirmed,
        onDeleteRequested = viewModel::onDeleteRequested,
        onDeleteConfirmed = viewModel::onDeleteConfirmed,
        onDeleteCancelled = viewModel::onDeleteCancelled,
        modifier = modifier
    )
}

/** Binds [ListDetailViewModel] to the stateless [ListDetailScreen]; [onLeft] fires once the user left the list. */
@Composable
fun ListDetailRoute(
    viewModel: ListDetailViewModel,
    onAddBook: () -> Unit,
    onBookClicked: (String) -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(state.left) { if (state.left) onLeft() }
    ListDetailScreen(
        state = state,
        onAddBook = onAddBook,
        onBookClicked = onBookClicked,
        onRemoveMember = viewModel::onRemoveMember,
        onCopyRequested = viewModel::onCopyRequested,
        onCopyDismissed = viewModel::onCopyDismissed,
        onCopyBook = viewModel::onCopyBook,
        modifier = modifier
    )
}

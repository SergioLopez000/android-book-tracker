package com.librosleidos.ui.lists

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/**
 * Binds [ListsViewModel] to the stateless [ListsScreen]; pure prop wiring. [onOpen] receives the
 * id of the tapped list; the list detail (next slice) is what it will navigate to.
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

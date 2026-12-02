package com.librosleidos.ui.lists

import android.content.ClipData
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

/**
 * Binds [ListsViewModel] to the stateless [ListsScreen]; pure prop wiring. [onOpen] receives the
 * id of the tapped list and navigates to the list detail.
 */
@Composable
fun ListsRoute(
    viewModel: ListsViewModel,
    modifier: Modifier = Modifier,
    onOpen: (String) -> Unit = {},
    onJoinRequested: () -> Unit = {}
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
        modifier = modifier,
        onJoinRequested = onJoinRequested
    )
}

/** Binds [ListDetailViewModel] to the stateless [ListDetailScreen]; [onLeft] fires once the user left the list. */
@Composable
fun ListDetailRoute(
    viewModel: ListDetailViewModel,
    onAddBook: () -> Unit,
    onBookClicked: (String) -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
    onInviteRequested: () -> Unit = {}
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
        modifier = modifier,
        onInviteRequested = onInviteRequested
    )
}

/** Binds [InviteViewModel]; copying uses the clipboard and sharing the Android share sheet. */
@Composable
fun InviteRoute(viewModel: InviteViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    InviteScreen(
        state = state,
        onCopy = {
            state.code?.let { code ->
                scope.launch {
                    clipboard.setClipEntry(
                        ClipEntry(ClipData.newPlainText("Invite code", displayCode(code)))
                    )
                }
            }
        },
        onShare = {
            state.code?.let { code ->
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, shareText(code))
                context.startActivity(Intent.createChooser(send, null))
            }
        },
        onRetry = viewModel::onRetry,
        modifier = modifier
    )
}

/** Binds [JoinViewModel]; [onJoined] receives the id of the list the user is now in. */
@Composable
fun JoinRoute(viewModel: JoinViewModel, onJoined: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(state.joinedListId) { state.joinedListId?.let(onJoined) }
    JoinScreen(
        state = state,
        onCodeChanged = viewModel::onCodeChanged,
        onJoin = viewModel::onJoin,
        modifier = modifier
    )
}

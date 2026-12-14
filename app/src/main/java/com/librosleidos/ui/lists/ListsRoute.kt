package com.librosleidos.ui.lists

import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Movie
import com.librosleidos.ui.components.RegisterTopBarSearch
import com.librosleidos.ui.components.SearchLabels
import com.librosleidos.ui.components.TopBarSearchHost
import com.librosleidos.ui.components.TopBarSearchSpec
import com.librosleidos.ui.list.SearchUiState
import kotlinx.coroutines.launch

/**
 * Binds [ListsViewModel] to the stateless [ListsScreen]; pure prop wiring. [onOpen] receives the
 * id of the tapped list and navigates to the list detail; [defaultKind] preselects the create dialog.
 */
@Composable
fun ListsRoute(
    viewModel: ListsViewModel,
    modifier: Modifier = Modifier,
    onOpen: (String) -> Unit = {},
    onJoinRequested: () -> Unit = {},
    defaultKind: ListKind = ListKind.BOOKS
) {
    val state by viewModel.uiState.collectAsState()
    ListsScreen(
        state = state,
        onOpen = onOpen,
        onCreateRequested = { viewModel.onCreateRequested(defaultKind) },
        onCreateKindSelected = viewModel::onCreateKindSelected,
        onCreateDismissed = viewModel::onCreateDismissed,
        onCreateConfirmed = viewModel::onCreateConfirmed,
        onDeleteRequested = viewModel::onDeleteRequested,
        onDeleteConfirmed = viewModel::onDeleteConfirmed,
        onDeleteCancelled = viewModel::onDeleteCancelled,
        modifier = modifier,
        onJoinRequested = onJoinRequested
    )
}

/** Binds the book [ListDetailViewModel]; [onLeft] fires once the user left the list. */
@Composable
fun ListDetailRoute(
    viewModel: ListDetailViewModel<Book>,
    onAddBook: () -> Unit,
    onBookClicked: (String) -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
    searchHost: TopBarSearchHost? = null,
    onInviteRequested: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val search by viewModel.searchState.collectAsState()
    val owner = remember { Any() }
    LaunchedEffect(state.left) { if (state.left) onLeft() }
    ListDetailSearch(
        host = searchHost,
        owner = owner,
        search = search,
        labels = SearchLabels(),
        onOpen = viewModel::onSearchOpened,
        onQueryChange = viewModel::onSearchQueryChanged,
        onClose = viewModel::onSearchClosed
    )
    ListDetailScreen(
        state = state,
        onAddBook = onAddBook,
        onBookClicked = { id ->
            viewModel.onSearchClosed()
            onBookClicked(id)
        },
        onRemoveMember = viewModel::onRemoveMember,
        onCopyRequested = viewModel::onCopyRequested,
        onCopyDismissed = viewModel::onCopyDismissed,
        onCopyBook = viewModel::onCopyEntry,
        modifier = modifier,
        onInviteRequested = onInviteRequested
    )
}

/** Binds the movie [ListDetailViewModel] (movies-section design D15) with the movie search labels. */
@Composable
fun MovieListDetailRoute(
    viewModel: ListDetailViewModel<Movie>,
    onAddMovie: () -> Unit,
    onMovieClicked: (String) -> Unit,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
    searchHost: TopBarSearchHost? = null,
    onInviteRequested: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val search by viewModel.searchState.collectAsState()
    val owner = remember { Any() }
    LaunchedEffect(state.left) { if (state.left) onLeft() }
    ListDetailSearch(
        host = searchHost,
        owner = owner,
        search = search,
        labels = SearchLabels(button = "Search movies", field = "Search by title or director"),
        onOpen = viewModel::onSearchOpened,
        onQueryChange = viewModel::onSearchQueryChanged,
        onClose = viewModel::onSearchClosed
    )
    MovieListDetailScreen(
        state = state,
        onAddMovie = onAddMovie,
        onMovieClicked = { id ->
            viewModel.onSearchClosed()
            onMovieClicked(id)
        },
        onRemoveMember = viewModel::onRemoveMember,
        onCopyRequested = viewModel::onCopyRequested,
        onCopyDismissed = viewModel::onCopyDismissed,
        onCopyMovie = viewModel::onCopyEntry,
        modifier = modifier,
        onInviteRequested = onInviteRequested
    )
}

/**
 * Shared search glue of the list detail (design D6, D10): registers the list's search in the activity's top
 * bar through [host] and closes it on system Back while open. Covered by [ListDetailRouteTest].
 */
@Composable
private fun ListDetailSearch(
    host: TopBarSearchHost?,
    owner: Any,
    search: SearchUiState,
    labels: SearchLabels,
    onOpen: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    RegisterTopBarSearch(
        host = host,
        spec = TopBarSearchSpec(
            owner = owner,
            onOpen = onOpen,
            onQueryChange = onQueryChange,
            onClose = onClose,
            tags = ListsTags.SEARCH,
            isOpen = search.isOpen,
            query = search.query,
            labels = labels
        )
    )
    BackHandler(enabled = search.isOpen, onBack = onClose)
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

/**
 * The `lists/{listId}` destination (design D15): a spinner (`list_detail_loading`) until the list's kind is
 * known, then [bookDetail] or [movieDetail]; "This list is not available." (`list_detail_unavailable`) when the
 * list is not among the user's lists.
 */
@Composable
fun ListDetailDestination(
    kindViewModel: ListKindViewModel,
    bookDetail: @Composable () -> Unit,
    movieDetail: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val kind by kindViewModel.state.collectAsState()
    when (val current = kind) {
        ListKindState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.testTag(ListsTags.LOADING))
        }

        ListKindState.Unavailable -> Text(
            text = "This list is not available.",
            modifier = modifier.padding(16.dp).testTag(ListsTags.UNAVAILABLE)
        )

        is ListKindState.Known -> when (current.kind) {
            ListKind.BOOKS -> bookDetail()
            ListKind.MOVIES -> movieDetail()
        }
    }
}

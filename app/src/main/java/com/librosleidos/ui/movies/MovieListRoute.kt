package com.librosleidos.ui.movies

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.ui.components.RegisterTopBarAction
import com.librosleidos.ui.components.RegisterTopBarSearch
import com.librosleidos.ui.components.RegisterTopBarTitle
import com.librosleidos.ui.components.SearchLabels
import com.librosleidos.ui.components.TopBarAction
import com.librosleidos.ui.components.TopBarSearchHost
import com.librosleidos.ui.components.TopBarSearchSpec

/** What TalkBack announces for the movie search (design D12). */
private val MovieSearchLabels = SearchLabels(
    button = "Search movies",
    field = "Search by title or director"
)

/**
 * The container binding [MovieListViewModel] to [MovieListScreen]
 * (movies-section design D12, D14). Registers the "My movies" title and the
 * movie search in the activity's top bar through [searchHost], closes the
 * search on system Back while open, and closes it before [onMovieClicked]
 * navigates. Not yet reachable: the Movies section destination is slice 9.
 *
 * want-to-read D10: the tabs report to `MovieListViewModel.onTabSelected`, so
 * the selected tab survives opening a movie and Back. [onAddRequested]
 * receives the selected tab, so "Add movie" on Want to watch opens the form
 * as want to watch (D12); "Mark as watched" reports the movie to
 * [onMarkFinished].
 */
@Composable
fun MovieListRoute(
    viewModel: MovieListViewModel,
    modifier: Modifier = Modifier,
    searchHost: TopBarSearchHost? = null,
    onAddRequested: (EntryStatus) -> Unit = {},
    onMovieClicked: (String) -> Unit = {},
    onStatsRequested: () -> Unit = {},
    onMarkFinished: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val search by viewModel.searchState.collectAsState()
    // A per-destination identity: passing the ViewModel on to another composable trips lint.
    val titleOwner = remember { Any() }
    RegisterTopBarTitle(host = searchHost, owner = titleOwner, title = "My movies")
    RegisterTopBarAction(
        host = searchHost,
        action = TopBarAction(
            owner = titleOwner,
            onClick = onStatsRequested,
            tag = MovieListTags.STATS_BUTTON,
            label = "Show movie statistics"
        )
    )
    RegisterTopBarSearch(
        host = searchHost,
        spec = TopBarSearchSpec(
            owner = viewModel,
            onOpen = viewModel::onSearchOpened,
            onQueryChange = viewModel::onSearchQueryChanged,
            onClose = viewModel::onSearchClosed,
            tags = MovieListTags.SEARCH,
            isOpen = search.isOpen,
            query = search.query,
            labels = MovieSearchLabels
        )
    )
    BackHandler(enabled = search.isOpen, onBack = viewModel::onSearchClosed)
    MovieListScreen(
        state = state,
        onSortSelected = viewModel::onSortSelected,
        onMinRatingSelected = viewModel::onMinRatingSelected,
        onDeleteRequested = viewModel::onDeleteRequested,
        onDeleteConfirmed = viewModel::onDeleteConfirmed,
        onDeleteCancelled = viewModel::onDeleteCancelled,
        onDateRangeSelected = viewModel::onDateRangeSelected,
        onTabSelected = viewModel::onTabSelected,
        onAddRequested = { onAddRequested(state.status) },
        onMovieClicked = { id ->
            viewModel.onSearchClosed()
            onMovieClicked(id)
        },
        modifier = modifier,
        onMarkFinished = { id ->
            viewModel.onSearchClosed()
            onMarkFinished(id)
        }
    )
}

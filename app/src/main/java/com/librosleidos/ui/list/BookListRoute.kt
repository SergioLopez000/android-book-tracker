package com.librosleidos.ui.list

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.ui.components.RegisterTopBarAction
import com.librosleidos.ui.components.RegisterTopBarSearch
import com.librosleidos.ui.components.TopBarAction
import com.librosleidos.ui.components.TopBarSearchHost
import com.librosleidos.ui.components.TopBarSearchSpec

/**
 * Task 5.3 (design: container/presentational split) — the container that
 * binds [BookListViewModel] state and events to the stateless
 * [BookListScreen]. Scaffold-only glue (prop wiring, no logic) — TDD-exempt,
 * covered indirectly by [BookListViewModelTest] and [BookListScreenTest].
 *
 * `viewModel` is constructor-injected rather than looked up from
 * `AppContainer`: real DI wiring is Phase 7. [onAddRequested] and
 * [onBookClicked] are navigation callbacks (task 7.2) — this route has no
 * NavHost to call back into on its own.
 *
 * List search (design D5, D6, D8): registers the My books search in the
 * activity's top bar through [searchHost] (the field reads the query
 * straight from the ViewModel's `searchState`), closes it on system Back while open, and closes and clears it
 * before [onBookClicked] navigates. Covered by [BookListRouteTest].
 *
 * want-to-read D10: the tabs report to `BookListViewModel.onTabSelected`, so
 * the selected tab survives opening a book and Back. [onAddRequested]
 * receives the selected tab, so "Add book" on Want to read opens the form as
 * want to read (D12); "Mark as read" reports the book to [onMarkFinished].
 */
@Composable
fun BookListRoute(
    viewModel: BookListViewModel,
    modifier: Modifier = Modifier,
    searchHost: TopBarSearchHost? = null,
    onAddRequested: (EntryStatus) -> Unit = {},
    onBookClicked: (String) -> Unit = {},
    onStatsRequested: () -> Unit = {},
    onMarkFinished: (String) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val search by viewModel.searchState.collectAsState()
    // A per-destination identity: passing the ViewModel on to another composable trips lint.
    val actionOwner = remember { Any() }
    RegisterTopBarAction(
        host = searchHost,
        action = TopBarAction(
            owner = actionOwner,
            onClick = onStatsRequested,
            tag = BookListTags.STATS_BUTTON,
            label = "Show book statistics"
        )
    )
    RegisterTopBarSearch(
        host = searchHost,
        spec = TopBarSearchSpec(
            owner = viewModel,
            onOpen = viewModel::onSearchOpened,
            onQueryChange = viewModel::onSearchQueryChanged,
            onClose = viewModel::onSearchClosed,
            tags = BookListTags.SEARCH,
            isOpen = search.isOpen,
            query = search.query
        )
    )
    BackHandler(enabled = search.isOpen, onBack = viewModel::onSearchClosed)
    BookListScreen(
        state = state,
        onSortSelected = viewModel::onSortSelected,
        onMinRatingSelected = viewModel::onMinRatingSelected,
        onDeleteRequested = viewModel::onDeleteRequested,
        onDeleteConfirmed = viewModel::onDeleteConfirmed,
        onDeleteCancelled = viewModel::onDeleteCancelled,
        onDateRangeSelected = viewModel::onDateRangeSelected,
        onTabSelected = viewModel::onTabSelected,
        onAddRequested = { onAddRequested(state.status) },
        onBookClicked = { id ->
            viewModel.onSearchClosed()
            onBookClicked(id)
        },
        modifier = modifier,
        onMarkFinished = { id ->
            viewModel.onSearchClosed()
            onMarkFinished(id)
        }
    )
}

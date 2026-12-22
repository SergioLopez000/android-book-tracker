package com.librosleidos.ui.movieedit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.librosleidos.ui.components.RegisterTopBarTitle
import com.librosleidos.ui.components.TopBarSearchHost
import kotlinx.coroutines.flow.collectLatest

/**
 * Container that binds [MovieEditViewModel] state and effects to the
 * stateless [MovieEditScreen], like [com.librosleidos.ui.edit.BookEditRoute].
 * Glue only; [onSaveCompleted] and [onCancelRequested] are navigation
 * callbacks. With a [searchHost] it shows the "Add movie" / "Edit movie" title.
 */
@Composable
fun MovieEditRoute(
    viewModel: MovieEditViewModel,
    onSaveCompleted: () -> Unit,
    onCancelRequested: () -> Unit,
    modifier: Modifier = Modifier,
    searchHost: TopBarSearchHost? = null,
    isEdit: Boolean = false
) {
    val state by viewModel.uiState.collectAsState()
    // A per-destination identity: passing the ViewModel on to another composable trips lint.
    val titleOwner = remember { Any() }
    RegisterTopBarTitle(
        host = searchHost,
        owner = titleOwner,
        title = if (isEdit) "Edit movie" else "Add movie"
    )

    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                MovieEditEffect.SaveCompleted -> onSaveCompleted()
            }
        }
    }

    MovieEditScreen(
        state = state,
        onTitleChanged = viewModel::onTitleChanged,
        onDirectorChanged = viewModel::onDirectorChanged,
        onYearChanged = viewModel::onYearChanged,
        onDateWatchedChanged = viewModel::onDateWatchedChanged,
        onRatingChanged = viewModel::onRatingChanged,
        onReviewChanged = viewModel::onReviewChanged,
        onPosterCleared = viewModel::onPosterCleared,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onSearchRequested = viewModel::onSearchRequested,
        onResultSelected = viewModel::onResultSelected,
        onStatusChanged = viewModel::onStatusChanged,
        onSaveRequested = viewModel::onSaveRequested,
        onCancelRequested = onCancelRequested,
        modifier = modifier
    )
}

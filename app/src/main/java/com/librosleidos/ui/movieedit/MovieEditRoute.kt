package com.librosleidos.ui.movieedit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.collectLatest

/**
 * Container that binds [MovieEditViewModel] state and effects to the
 * stateless [MovieEditScreen], like [com.librosleidos.ui.edit.BookEditRoute].
 * Glue only; [onSaveCompleted] and [onCancelRequested] are navigation
 * callbacks (the NavHost arrives in a later slice).
 */
@Composable
fun MovieEditRoute(
    viewModel: MovieEditViewModel,
    onSaveCompleted: () -> Unit,
    onCancelRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()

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
        onSaveRequested = viewModel::onSaveRequested,
        onCancelRequested = onCancelRequested,
        modifier = modifier
    )
}

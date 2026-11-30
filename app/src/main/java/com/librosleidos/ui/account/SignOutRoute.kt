package com.librosleidos.ui.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel

/** Binds [SignOutViewModel] to the stateless [SignOutControl]; pure prop wiring. */
@Composable
fun SignOutRoute(
    factory: ViewModelProvider.Factory,
    modifier: Modifier = Modifier,
    viewModel: SignOutViewModel = viewModel(factory = factory)
) {
    val state by viewModel.uiState.collectAsState()
    SignOutControl(
        state = state,
        onSignOutRequested = viewModel::onSignOutRequested,
        onSignOutConfirmed = viewModel::onSignOutConfirmed,
        onSignOutCancelled = viewModel::onSignOutCancelled,
        modifier = modifier
    )
}

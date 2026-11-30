package com.librosleidos.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel

/** Binds [SignInViewModel] to the stateless [SignInScreen]; pure prop wiring. */
@Composable
fun SignInRoute(
    factory: ViewModelProvider.Factory,
    onForgotPasswordRequested: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SignInViewModel = viewModel(factory = factory)
) {
    val state by viewModel.uiState.collectAsState()
    SignInScreen(
        state = state,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onSignInRequested = viewModel::onSignInRequested,
        onRegisterRequested = viewModel::onRegisterRequested,
        onGoogleSignInRequested = viewModel::onGoogleSignInRequested,
        onForgotPasswordRequested = onForgotPasswordRequested,
        modifier = modifier
    )
}

/** Binds [PasswordResetViewModel] to the stateless [PasswordResetScreen]; pure prop wiring. */
@Composable
fun PasswordResetRoute(
    factory: ViewModelProvider.Factory,
    onBackRequested: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PasswordResetViewModel = viewModel(factory = factory)
) {
    val state by viewModel.uiState.collectAsState()
    PasswordResetScreen(
        state = state,
        onEmailChanged = viewModel::onEmailChanged,
        onSendRequested = viewModel::onSendRequested,
        onBackRequested = onBackRequested,
        modifier = modifier
    )
}

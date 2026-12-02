package com.librosleidos.ui.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/**
 * Binds [DeleteAccountViewModel] to the stateless [DeleteAccountScreen] and shows the password dialog of
 * [prompt] when reauthentication asks for it. Once the account is gone the auth gate shows
 * the sign-in screen. Pure prop wiring.
 */
@Composable
fun DeleteAccountRoute(
    viewModel: DeleteAccountViewModel,
    prompt: ReauthPasswordPrompt,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val request by prompt.request.collectAsState()
    DeleteAccountScreen(
        state = state,
        onConfirmationChanged = viewModel::onConfirmationChanged,
        onDelete = viewModel::onDelete,
        onCancel = onCancel,
        modifier = modifier
    )
    request?.let { PasswordPromptDialog(it, onSubmit = prompt::submit, onCancel = prompt::cancel) }
}

package com.librosleidos.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Password reset destination (spec user-auth: Password Reset; design P6). The
 * confirmation is the same for known and unknown emails. Stateless:
 * [PasswordResetRoute] binds the ViewModel.
 */
@Composable
fun PasswordResetScreen(
    state: PasswordResetUiState,
    onEmailChanged: (String) -> Unit,
    onSendRequested: () -> Unit,
    onBackRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(PasswordResetTags.SCREEN)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Reset your password", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = state.email,
            onValueChange = onEmailChanged,
            modifier = Modifier.fillMaxWidth().testTag(PasswordResetTags.EMAIL_FIELD),
            label = { Text("Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        when (state.status) {
            PasswordResetStatus.SENT -> Text(
                text = "If an account exists for this email, a reset link is on its way.",
                modifier = Modifier.testTag(PasswordResetTags.CONFIRMATION)
            )

            null -> Unit

            else -> Text(
                text = state.status.message(),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(PasswordResetTags.ERROR)
            )
        }
        if (state.isLoading) {
            CircularProgressIndicator(modifier = Modifier.testTag(PasswordResetTags.LOADING))
        }
        Button(
            onClick = onSendRequested,
            enabled = !state.isLoading,
            modifier = Modifier.testTag(PasswordResetTags.SEND_BUTTON)
        ) { Text("Send reset link") }
        TextButton(
            onClick = onBackRequested,
            modifier = Modifier.testTag(PasswordResetTags.BACK_BUTTON)
        ) { Text("Back to sign in") }
    }
}

private fun PasswordResetStatus.message(): String = when (this) {
    PasswordResetStatus.INVALID_EMAIL -> "Enter a valid email address."
    PasswordResetStatus.NETWORK -> "No connection. Check your network and try again."
    PasswordResetStatus.FAILED, PasswordResetStatus.SENT -> "Something went wrong. Try again."
}

package com.librosleidos.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.librosleidos.ui.e2eRoot

/**
 * Stateless delete account screen: names the irreversible loss and asks the user to type the confirmation
 * word before the delete button works (spec account-deletion "Deletion Entry Point With Confirmation").
 * [DeleteAccountRoute] binds [DeleteAccountViewModel] to it.
 */
@Composable
fun DeleteAccountScreen(
    state: DeleteAccountUiState,
    onConfirmationChanged: (String) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = "Delete account", style = MaterialTheme.typography.headlineSmall)
        Text(DeleteAccountMessages.WARNING, modifier = Modifier.testTag(DeleteAccountTags.WARNING))
        OutlinedTextField(
            value = state.confirmation,
            onValueChange = onConfirmationChanged,
            label = { Text("Type ${DeleteAccountMessages.CONFIRM_WORD} to confirm") },
            enabled = !state.isDeleting,
            singleLine = true,
            modifier = Modifier.testTag(DeleteAccountTags.CONFIRMATION_FIELD)
        )
        state.message?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(DeleteAccountTags.MESSAGE)
            )
        }
        if (state.isDeleting) {
            CircularProgressIndicator(
                Modifier.testTag(DeleteAccountTags.PROGRESS)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onDelete,
                enabled = state.canDelete && !state.isDeleting,
                modifier = Modifier.testTag(DeleteAccountTags.CONFIRM_BUTTON)
            ) { Text("Delete my account") }
            TextButton(
                onClick = onCancel,
                enabled = !state.isDeleting,
                modifier = Modifier.testTag(DeleteAccountTags.CANCEL_BUTTON)
            ) { Text("Cancel") }
        }
    }
}

/** Asks for the password of an email account before it is deleted (see [ReauthPasswordPrompt]). */
@Composable
fun PasswordPromptDialog(
    request: PasswordRequest,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit
) {
    var password by remember(request) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        modifier = Modifier.e2eRoot().testTag(DeleteAccountTags.PASSWORD_DIALOG),
        title = { Text("Confirm it is you") },
        text = {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password for ${request.email}") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.testTag(DeleteAccountTags.PASSWORD_FIELD)
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(password) },
                modifier = Modifier.testTag(DeleteAccountTags.PASSWORD_CONFIRM)
            ) { Text("Continue") }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag(DeleteAccountTags.PASSWORD_CANCEL)
            ) { Text("Cancel") }
        }
    )
}

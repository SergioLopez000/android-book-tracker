package com.librosleidos.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librosleidos.ui.e2eRoot

/**
 * The sign-out action for the list screen, with the unsynced-writes warning the
 * user must confirm (spec user-auth "Unsynced writes trigger a warning"; design
 * P4). Stateless: [SignOutRoute] binds the ViewModel.
 */
@Composable
fun SignOutControl(
    state: SignOutUiState,
    onSignOutRequested: () -> Unit,
    onSignOutConfirmed: () -> Unit,
    onSignOutCancelled: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.failed) {
            Text(
                text = "Could not sign out. Try again.",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(SignOutTags.ERROR)
            )
        }
        TextButton(
            onClick = onSignOutRequested,
            enabled = !state.isWorking,
            modifier = Modifier.testTag(SignOutTags.BUTTON)
        ) { Text("Sign out") }
    }

    if (state.showWarning) {
        AlertDialog(
            onDismissRequest = onSignOutCancelled,
            modifier = Modifier.e2eRoot().testTag(SignOutTags.WARNING_DIALOG),
            title = { Text("Sign out?") },
            text = {
                Text(
                    "Some of your changes have not been synced yet. " +
                        "If you sign out now, those unsynced changes will be lost."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onSignOutConfirmed,
                    modifier = Modifier.testTag(SignOutTags.CONFIRM_BUTTON)
                ) { Text("Sign out anyway") }
            },
            dismissButton = {
                TextButton(
                    onClick = onSignOutCancelled,
                    modifier = Modifier.testTag(SignOutTags.CANCEL_BUTTON)
                ) { Text("Cancel") }
            }
        )
    }
}

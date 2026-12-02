package com.librosleidos.ui.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Stateless invite screen: the code, when it expires, and copy/share. [InviteRoute] performs both actions. */
@Composable
fun InviteScreen(
    state: InviteUiState,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = "Invite to this list", style = MaterialTheme.typography.headlineSmall)
        if (state.isLoading) CircularProgressIndicator()
        state.message?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(ListsTags.INVITE_MESSAGE)
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.testTag(ListsTags.INVITE_RETRY_BUTTON)
            ) { Text("Try again") }
        }
        state.code?.let {
            Text(
                text = displayCode(it),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag(ListsTags.INVITE_CODE)
            )
        }
        state.expiresAt?.let {
            val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withZone(ZoneId.systemDefault()).format(it)
            Text(text = "Expires on $date", modifier = Modifier.testTag(ListsTags.INVITE_EXPIRY))
            Row {
                TextButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag(ListsTags.INVITE_COPY_BUTTON)
                ) { Text("Copy") }
                TextButton(
                    onClick = onShare,
                    modifier = Modifier.testTag(ListsTags.INVITE_SHARE_BUTTON)
                ) { Text("Share") }
            }
        }
    }
}

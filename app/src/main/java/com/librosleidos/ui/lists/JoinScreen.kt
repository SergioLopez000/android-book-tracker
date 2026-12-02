package com.librosleidos.ui.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Stateless join screen: type an invite code and join. [JoinRoute] binds [JoinViewModel] to it. */
@Composable
fun JoinScreen(
    state: JoinUiState,
    onCodeChanged: (String) -> Unit,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = "Join a list", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = state.code,
            onValueChange = onCodeChanged,
            label = { Text("Invite code") },
            isError = state.message != null,
            singleLine = true,
            modifier = Modifier.testTag(ListsTags.JOIN_CODE_FIELD)
        )
        state.message?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(ListsTags.JOIN_MESSAGE)
            )
        }
        Button(
            onClick = onJoin,
            enabled = !state.isJoining,
            modifier = Modifier.testTag(ListsTags.JOIN_CONFIRM_BUTTON)
        ) { Text("Join") }
    }
}

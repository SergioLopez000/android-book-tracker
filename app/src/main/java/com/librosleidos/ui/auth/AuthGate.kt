package com.librosleidos.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import com.librosleidos.domain.model.AuthState
import kotlinx.coroutines.flow.Flow

/**
 * Chooses between the sign-in screen and the signed-in content from the auth
 * state (spec user-auth: Sign-In Required, State change drives navigation;
 * design D9). Until the first emission neither is shown, so a persisted
 * session never flashes the sign-in screen at cold start. The signed-in
 * content is keyed by uid, so switching users rebuilds it.
 */
@Composable
fun AuthGate(
    authState: Flow<AuthState>,
    signedOut: @Composable () -> Unit,
    signedIn: @Composable (uid: String) -> Unit
) {
    val state by authState.collectAsState(initial = null)
    when (val current = state) {
        null -> Unit
        AuthState.SignedOut -> signedOut()
        is AuthState.SignedIn -> key(current.uid) { signedIn(current.uid) }
    }
}

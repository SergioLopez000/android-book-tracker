package com.librosleidos.domain.port

import com.librosleidos.domain.model.AuthState
import kotlinx.coroutines.flow.Flow

/**
 * Authentication port (design D1, D5). [authState] replays the current state
 * to every new collector and emits again on each change, so screens and use
 * cases can be tested on the JVM with a fake. Sign-in contracts arrive with
 * the sign-in UI (slice 2b).
 */
interface AuthGateway {
    val authState: Flow<AuthState>
    suspend fun signOut()
}

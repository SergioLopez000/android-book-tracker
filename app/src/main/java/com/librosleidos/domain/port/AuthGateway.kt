package com.librosleidos.domain.port

import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.model.AuthState
import kotlinx.coroutines.flow.Flow

/**
 * Authentication port (design D1, D5). [authState] replays the current state
 * to every new collector and emits again on each change, so screens and use
 * cases can be tested on the JVM with a fake. A successful sign-in is observed
 * through [authState]; the methods only report how the request ended.
 */
interface AuthGateway {
    val authState: Flow<AuthState>
    suspend fun signOut()
    suspend fun signInWithEmail(email: String, password: String): AuthResult
    suspend fun register(email: String, password: String): AuthResult
    suspend fun sendPasswordReset(email: String): AuthResult
    suspend fun signInWithGoogle(): AuthResult
}

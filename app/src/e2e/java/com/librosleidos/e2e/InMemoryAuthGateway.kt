package com.librosleidos.e2e

import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.port.AuthGateway
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Test-only [AuthGateway] (spec e2e-testing: Test-Only In-Memory Wiring). It
 * starts signed in as a synthetic user by default and makes no network call.
 * [signInAs] lets a test switch users without restarting the app; the sign-in
 * flows succeed offline so the same screens work against it.
 */
class InMemoryAuthGateway(initial: AuthState = AuthState.SignedIn(TEST_UID)) : AuthGateway {

    private val state = MutableStateFlow(initial)

    override val authState: Flow<AuthState> = state

    override suspend fun signOut() {
        state.value = AuthState.SignedOut
    }

    override suspend fun signInWithEmail(email: String, password: String): AuthResult {
        signInAs("e2e-$email")
        return AuthResult.Success
    }

    override suspend fun register(email: String, password: String): AuthResult =
        signInWithEmail(email, password)

    override suspend fun sendPasswordReset(email: String): AuthResult = AuthResult.Success

    override suspend fun signInWithGoogle(): AuthResult {
        signInAs(TEST_UID)
        return AuthResult.Success
    }

    fun signInAs(uid: String) {
        state.value = AuthState.SignedIn(uid)
    }

    companion object {
        const val TEST_UID = "e2e-test-user"
    }
}

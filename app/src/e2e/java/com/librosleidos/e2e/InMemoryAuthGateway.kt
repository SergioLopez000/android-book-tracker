package com.librosleidos.e2e

import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.port.AuthGateway
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Test-only [AuthGateway] (spec e2e-testing: Test-Only In-Memory Wiring). It
 * starts signed in as a synthetic user by default and makes no network call.
 * [signInAs] lets a test switch users without restarting the app.
 */
class InMemoryAuthGateway(initial: AuthState = AuthState.SignedIn(TEST_UID)) : AuthGateway {

    private val state = MutableStateFlow(initial)

    override val authState: Flow<AuthState> = state

    override suspend fun signOut() {
        state.value = AuthState.SignedOut
    }

    fun signInAs(uid: String) {
        state.value = AuthState.SignedIn(uid)
    }

    companion object {
        const val TEST_UID = "e2e-test-user"
    }
}

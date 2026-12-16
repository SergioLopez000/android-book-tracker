package com.librosleidos.ui.auth

import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.port.AuthGateway
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Fake [AuthGateway] for the sign-in ViewModel tests: every call is recorded in
 * [calls] and answered with [result]; setting [gate] suspends the call until it
 * is completed, to observe the loading state.
 */
class FakeAuthGateway(
    var result: AuthResult = AuthResult.Success,
    initialState: AuthState = AuthState.SignedOut
) : AuthGateway {
    val calls = mutableListOf<String>()
    var gate: CompletableDeferred<Unit>? = null

    override val authState: Flow<AuthState> = flowOf(initialState)

    override suspend fun signOut() = Unit

    override suspend fun signInWithEmail(email: String, password: String) =
        answer("signIn:$email:$password")

    override suspend fun register(email: String, password: String) =
        answer("register:$email:$password")

    override suspend fun sendPasswordReset(email: String) = answer("reset:$email")

    override suspend fun signInWithGoogle() = answer("google")

    private suspend fun answer(call: String): AuthResult {
        calls += call
        gate?.await()
        return result
    }
}

package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.port.AuthGateway
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** [AuthGateway] over an [AuthRemote] (design D1): the listener becomes a cold [Flow]. */
class FirebaseAuthGateway(
    private val remote: AuthRemote,
    private val googleSource: GoogleCredentialSource
) : AuthGateway {

    override val authState: Flow<AuthState> = callbackFlow {
        val registration = remote.addAuthStateListener { uid ->
            trySend(if (uid == null) AuthState.SignedOut else AuthState.SignedIn(uid))
        }
        awaitClose { registration.close() }
    }.distinctUntilChanged()

    override suspend fun signOut() = remote.signOut()

    override suspend fun signInWithEmail(email: String, password: String): AuthResult =
        remote.signInWithEmail(email, password)

    override suspend fun register(email: String, password: String): AuthResult =
        remote.register(email, password)

    override suspend fun sendPasswordReset(email: String): AuthResult =
        remote.sendPasswordReset(email)

    override suspend fun signInWithGoogle(): AuthResult = googleSource.signIn()
}

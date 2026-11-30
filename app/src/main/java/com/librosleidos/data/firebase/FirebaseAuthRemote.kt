package com.librosleidos.data.firebase

import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult
import kotlinx.coroutines.tasks.await

/**
 * The real [AuthRemote]: delegates to [FirebaseAuth]. SDK glue whose only logic
 * is [toAuthFailure] (unit-tested); the listener contract is exercised through
 * a fake in `FirebaseAuthGatewayTest`.
 */
class FirebaseAuthRemote(private val auth: FirebaseAuth = FirebaseAuth.getInstance()) : AuthRemote {

    override fun addAuthStateListener(listener: (uid: String?) -> Unit): AutoCloseable {
        val sdkListener = FirebaseAuth.AuthStateListener { listener(it.currentUser?.uid) }
        auth.addAuthStateListener(sdkListener)
        return AutoCloseable { auth.removeAuthStateListener(sdkListener) }
    }

    override suspend fun signOut() = auth.signOut()

    override suspend fun signInWithEmail(email: String, password: String): AuthResult =
        request { auth.signInWithEmailAndPassword(email, password).await() }

    override suspend fun register(email: String, password: String): AuthResult =
        request { auth.createUserWithEmailAndPassword(email, password).await() }

    override suspend fun sendPasswordReset(email: String): AuthResult =
        request { auth.sendPasswordResetEmail(email).await() }

    override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult = request {
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    private suspend fun request(call: suspend () -> Unit): AuthResult = try {
        call()
        AuthResult.Success
    } catch (error: FirebaseException) {
        AuthResult.Failure(error.toAuthFailure())
    }
}

/** Maps an SDK error to the domain's [AuthFailure]; order matters (weak password is a credentials error). */
internal fun Throwable.toAuthFailure(): AuthFailure = when (this) {
    is FirebaseNetworkException -> AuthFailure.Network
    is FirebaseAuthWeakPasswordException -> AuthFailure.WeakPassword
    is FirebaseAuthInvalidCredentialsException -> AuthFailure.InvalidCredentials
    is FirebaseAuthUserCollisionException -> AuthFailure.EmailAlreadyInUse
    is FirebaseAuthInvalidUserException -> AuthFailure.UserNotFound
    else -> AuthFailure.Unknown
}

package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthResult

/**
 * Thin seam over the Firebase Auth SDK (design D1) so [FirebaseAuthGateway]
 * stays pure-JVM testable. It deals only in user ids and [AuthResult], never in
 * SDK types: the sign-in calls report SDK errors as [AuthResult.Failure].
 */
interface AuthRemote {
    /**
     * Registers [listener]. It is invoked at once with the current user id
     * (`null` when signed out) and again on every change. Closing the returned
     * handle unregisters it.
     */
    fun addAuthStateListener(listener: (uid: String?) -> Unit): AutoCloseable

    suspend fun signOut()

    suspend fun signInWithEmail(email: String, password: String): AuthResult

    suspend fun register(email: String, password: String): AuthResult

    suspend fun sendPasswordReset(email: String): AuthResult

    /** Signs in with a Google ID token (Firebase `signInWithCredential`). */
    suspend fun signInWithGoogleIdToken(idToken: String): AuthResult
}

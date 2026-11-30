package com.librosleidos.data.firebase

/**
 * Thin seam over the Firebase Auth SDK (design D1) so [FirebaseAuthGateway]
 * stays pure-JVM testable. It deals only in user ids, never in SDK types.
 */
interface AuthRemote {
    /**
     * Registers [listener]. It is invoked at once with the current user id
     * (`null` when signed out) and again on every change. Closing the returned
     * handle unregisters it.
     */
    fun addAuthStateListener(listener: (uid: String?) -> Unit): AutoCloseable

    suspend fun signOut()
}

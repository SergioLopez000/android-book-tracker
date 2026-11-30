package com.librosleidos.data.firebase

import com.google.firebase.auth.FirebaseAuth

/**
 * The real [AuthRemote]: delegates to [FirebaseAuth]. SDK glue with no logic of
 * its own, so it has no unit test; the listener contract is exercised through
 * a fake in `FirebaseAuthGatewayTest`.
 */
class FirebaseAuthRemote(private val auth: FirebaseAuth = FirebaseAuth.getInstance()) : AuthRemote {

    override fun addAuthStateListener(listener: (uid: String?) -> Unit): AutoCloseable {
        val sdkListener = FirebaseAuth.AuthStateListener { listener(it.currentUser?.uid) }
        auth.addAuthStateListener(sdkListener)
        return AutoCloseable { auth.removeAuthStateListener(sdkListener) }
    }

    override suspend fun signOut() = auth.signOut()
}

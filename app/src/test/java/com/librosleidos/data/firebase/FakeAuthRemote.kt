package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthResult

/**
 * Fake [AuthRemote] mimicking the Firebase listener contract (the registered
 * listener is invoked at once with the current user, then on every change).
 * Every sign-in call is recorded in [calls] and answered with [result].
 */
class FakeAuthRemote(initialUid: String? = null, var result: AuthResult = AuthResult.Success) :
    AuthRemote {
    private var uid: String? = initialUid
    private val listeners = mutableListOf<(String?) -> Unit>()
    val calls = mutableListOf<String>()

    val listenerCount: Int get() = listeners.size

    override fun addAuthStateListener(listener: (String?) -> Unit): AutoCloseable {
        listeners += listener
        listener(uid)
        return AutoCloseable { listeners -= listener }
    }

    override suspend fun signOut() = change(null)

    override suspend fun signInWithEmail(email: String, password: String): AuthResult =
        answer("signIn:$email:$password")

    override suspend fun register(email: String, password: String): AuthResult =
        answer("register:$email:$password")

    override suspend fun sendPasswordReset(email: String): AuthResult = answer("reset:$email")

    override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult =
        answer("google:$idToken")

    fun change(newUid: String?) {
        uid = newUid
        listeners.toList().forEach { it(newUid) }
    }

    private fun answer(call: String): AuthResult {
        calls += call
        return result
    }
}

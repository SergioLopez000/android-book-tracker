package com.librosleidos.data.firebase

import com.google.firebase.FirebaseException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.librosleidos.domain.model.AuthResult
import kotlinx.coroutines.tasks.await

/**
 * The real [ReauthRemote]: SDK glue over [FirebaseAuth] with no logic of its own, covered by the manual
 * deletion check. After reauthenticating it forces an ID token refresh (`getIdToken(true)`), without which
 * `currentUser.delete()` can still fail with a requires-recent-login error.
 */
class FirebaseReauthRemote(private val auth: () -> FirebaseAuth = { FirebaseAuth.getInstance() }) :
    ReauthRemote {

    override fun method(): ReauthMethod {
        val user = auth().currentUser ?: return ReauthMethod.Unsupported
        val providers = user.providerData.map { it.providerId }
        val email = user.email
        return when {
            GoogleAuthProvider.PROVIDER_ID in providers -> ReauthMethod.Google

            EmailAuthProvider.PROVIDER_ID in providers && email != null -> ReauthMethod.Password(
                email
            )

            else -> ReauthMethod.Unsupported
        }
    }

    override suspend fun withPassword(email: String, password: String): AuthResult =
        reauthenticate(EmailAuthProvider.getCredential(email, password))

    override suspend fun withGoogleIdToken(idToken: String): AuthResult =
        reauthenticate(GoogleAuthProvider.getCredential(idToken, null))

    private suspend fun reauthenticate(credential: AuthCredential): AuthResult = try {
        val user = requireNotNull(auth().currentUser) { "No signed-in user" }
        user.reauthenticate(credential).await()
        user.getIdToken(true).await()
        AuthResult.Success
    } catch (error: FirebaseException) {
        AuthResult.Failure(error.toAuthFailure())
    }
}

package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult

/** How the signed-in user proves who they are again. */
sealed interface ReauthMethod {
    data class Password(val email: String) : ReauthMethod
    data object Google : ReauthMethod
    data object Unsupported : ReauthMethod
}

/**
 * Seam over the Firebase Auth SDK for reauthentication. Both calls reauthenticate the current user and must
 * then refresh the ID token, so `auth_time` is new and `currentUser.delete()` is not refused for a stale
 * login.
 */
interface ReauthRemote {
    fun method(): ReauthMethod

    suspend fun withPassword(email: String, password: String): AuthResult

    suspend fun withGoogleIdToken(idToken: String): AuthResult
}

/** Asks the user for the password of [email]; `null` when the user dismisses the prompt. */
fun interface PasswordPrompt {
    suspend fun requestPassword(email: String): String?
}

/** The [Reauthenticator]: signs in again with the provider of the account (spec account-deletion). */
class ProviderReauthenticator(
    private val remote: ReauthRemote,
    private val google: GoogleCredentialProvider,
    private val password: PasswordPrompt
) : Reauthenticator {

    override suspend fun reauthenticate(): AuthResult = when (val method = remote.method()) {
        is ReauthMethod.Password -> password.requestPassword(method.email)
            ?.let { remote.withPassword(method.email, it) }
            ?: AuthResult.Cancelled

        ReauthMethod.Google -> when (val outcome = google.getIdToken()) {
            is GoogleTokenResult.Token -> remote.withGoogleIdToken(outcome.idToken)
            GoogleTokenResult.Cancelled -> AuthResult.Cancelled
            GoogleTokenResult.Failed -> AuthResult.Failure(AuthFailure.Unknown)
        }

        ReauthMethod.Unsupported -> AuthResult.Failure(AuthFailure.Unknown)
    }
}

package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthFailure
import com.librosleidos.domain.model.AuthResult

/** What the Google account chooser produced. */
sealed interface GoogleTokenResult {
    data class Token(val idToken: String) : GoogleTokenResult
    data object Cancelled : GoogleTokenResult
    data object Failed : GoogleTokenResult
}

/** Seam over Android Credential Manager (needs an Activity), fakeable on the JVM. */
fun interface GoogleCredentialProvider {
    suspend fun getIdToken(): GoogleTokenResult
}

/**
 * Google sign-in flow (spec user-auth: Google Sign-In): asks the [provider] for
 * an ID token and hands it to Firebase. A dismissed chooser is
 * [AuthResult.Cancelled], never an error.
 */
class GoogleCredentialSource(
    private val provider: GoogleCredentialProvider,
    private val remote: AuthRemote
) {
    suspend fun signIn(): AuthResult = when (val outcome = provider.getIdToken()) {
        is GoogleTokenResult.Token -> remote.signInWithGoogleIdToken(outcome.idToken)
        GoogleTokenResult.Cancelled -> AuthResult.Cancelled
        GoogleTokenResult.Failed -> AuthResult.Failure(AuthFailure.Unknown)
    }
}

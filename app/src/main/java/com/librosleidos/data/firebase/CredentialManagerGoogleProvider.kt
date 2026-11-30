package com.librosleidos.data.firebase

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/**
 * The real [GoogleCredentialProvider]: Android Credential Manager with the
 * `googleid` library. SDK glue with no logic of its own, so it has no unit
 * test; the flow around it is covered by `GoogleCredentialSourceTest`.
 * [serverClientId] is the web client id from `google-services.json`;
 * [activityContext] returns the foreground activity, which Credential Manager
 * needs to show the account chooser (`null` when none is available).
 */
class CredentialManagerGoogleProvider(
    private val serverClientId: String,
    private val activityContext: () -> Context?
) : GoogleCredentialProvider {

    override suspend fun getIdToken(): GoogleTokenResult {
        val context = activityContext() ?: return GoogleTokenResult.Failed
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(serverClientId)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = CredentialManager.create(
                context
            ).getCredential(context, request).credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                GoogleTokenResult.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                GoogleTokenResult.Failed
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleTokenResult.Cancelled
        } catch (_: NoCredentialException) {
            // No Google account on the device: reported like any other provider failure.
            GoogleTokenResult.Failed
        } catch (_: GetCredentialException) {
            GoogleTokenResult.Failed
        } catch (_: GoogleIdTokenParsingException) {
            GoogleTokenResult.Failed
        }
    }
}

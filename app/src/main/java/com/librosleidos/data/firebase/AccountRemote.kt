package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthResult
import java.time.Instant

/** Signs the user in again with the provider they used, before the account is deleted (design D1). */
fun interface Reauthenticator {
    suspend fun reauthenticate(): AuthResult
}

/**
 * Thin seam over the Firebase Auth and Firestore SDKs for account deletion (design "Account Deletion"),
 * so [FirebaseAccountDeletion] stays pure-JVM testable. Reads are server-sourced and throw
 * [NeedsConnectionException] when offline. Deleting documents goes through [ListsRemote.deleteDocuments].
 */
interface AccountRemote {
    suspend fun requireOnline(uid: String)

    /** The `auth_time` of the current user's ID token, `null` when unknown. */
    suspend fun lastSignInAt(): Instant?

    /** The codes in the private index `users/{uid}/invites` (design D14). */
    suspend fun ownInviteCodes(uid: String): List<String>

    suspend fun inviteExists(code: String): Boolean

    /** The ids of the lists holding a member entry of [uid]. */
    suspend fun membershipListIds(uid: String): List<String>

    /** The paths of every document under `users/{uid}`. */
    suspend fun userDocumentPaths(uid: String): List<String>

    /** Deletes the authentication user. */
    suspend fun deleteUser()
}

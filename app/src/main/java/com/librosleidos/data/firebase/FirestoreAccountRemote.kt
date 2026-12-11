package com.librosleidos.data.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.time.Instant
import kotlinx.coroutines.tasks.await

/**
 * The real [AccountRemote]: SDK glue over [FirebaseAuth] and Firestore with no logic of its own, covered
 * by the manual deletion check. Reads are server-sourced; `UNAVAILABLE` means offline.
 */
class FirestoreAccountRemote(
    private val store: PersistentFirestore = PersistentFirestore(),
    private val auth: () -> FirebaseAuth = { FirebaseAuth.getInstance() }
) : AccountRemote {

    private val db get() = store.get()

    override suspend fun requireOnline(uid: String) {
        online { db.document("users/$uid/books/probe").get(Source.SERVER).await() }
    }

    override suspend fun lastSignInAt(): Instant? {
        val seconds = auth().currentUser?.getIdToken(false)?.await()?.claims?.get("auth_time")
        return (seconds as? Number)?.let { Instant.ofEpochSecond(it.toLong()) }
    }

    override suspend fun ownInviteCodes(uid: String): List<String> =
        online { db.collection("users/$uid/invites").get(Source.SERVER).await() }
            .documents.map { it.id }

    override suspend fun inviteExists(code: String): Boolean =
        online { db.document("invites/$code").get(Source.SERVER).await() }.exists()

    override suspend fun membershipListIds(uid: String): List<String> =
        online { db.collectionGroup("members").whereEqualTo("uid", uid).get(Source.SERVER).await() }
            .documents.mapNotNull { it.reference.parent.parent?.id }

    override suspend fun userDocumentPaths(uid: String): List<String> =
        USER_COLLECTIONS.flatMap { collection ->
            online { db.collection("users/$uid/$collection").get(Source.SERVER).await() }
                .documents.map { it.reference.path }
        }

    override suspend fun deleteUser() {
        auth().currentUser?.delete()?.await()
    }

    private suspend fun <T> online(call: suspend () -> T): T = try {
        call()
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) throw NeedsConnectionException()
        throw e
    }

    companion object {
        /**
         * The collections under `users/{uid}` that account deletion empties (spec account-deletion
         * "Data and Account Removed"; movies-section design D10).
         */
        val USER_COLLECTIONS: List<String> = listOf("books", "movies", "invites")
    }
}

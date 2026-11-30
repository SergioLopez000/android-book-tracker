package com.librosleidos.data.firebase

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * The real [BooksRemote]: SDK glue over [FirebaseFirestore] with offline
 * persistence on (spec cloud-book-sync "Offline Read"). The field mapping is
 * unit-tested in `BookMapperTest`; the listener and write behaviour is covered
 * by `FirestoreEmulatorIT` against the Firestore emulator. The SDK is touched
 * only on first use so building the app graph never opens the cache.
 */
class FirestoreBooksRemote(firestore: () -> FirebaseFirestore = ::persistentFirestore) :
    BooksRemote {

    private val db by lazy(firestore)

    override fun observe(collection: String): Flow<List<RemoteBook>> = callbackFlow {
        val registration = db.collection(collection).addSnapshotListener { snapshot, error ->
            if (snapshot != null) {
                trySend(
                    snapshot.documents.mapNotNull { document ->
                        document.data?.toBookDto()?.let { RemoteBook(document.id, it) }
                    }
                )
            } else {
                // A terminated listener (for example after a sign-out) must not crash the collector.
                Log.w(TAG, "Listener on $collection ended", error)
                close()
            }
        }
        awaitClose { registration.remove() }
    }

    override fun set(collection: String, id: String, dto: BookDto, onFailure: (Throwable) -> Unit) {
        db.collection(collection).document(id)
            .set(dto.toFields(updatedAt = FieldValue.serverTimestamp()))
            .addOnFailureListener(onFailure)
    }

    override fun delete(collection: String, id: String, onFailure: (Throwable) -> Unit) {
        db.collection(collection).document(id).delete().addOnFailureListener(onFailure)
    }

    private companion object {
        const val TAG = "FirestoreBooksRemote"
    }
}

/** The shared instance with the persistent local cache enabled explicitly. */
private fun persistentFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance().apply {
    firestoreSettings = FirebaseFirestoreSettings.Builder()
        .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
        .build()
}

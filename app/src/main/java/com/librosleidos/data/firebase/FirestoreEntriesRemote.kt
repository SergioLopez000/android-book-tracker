package com.librosleidos.data.firebase

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * The real [EntriesRemote] (movies-section design D5): SDK glue over
 * [FirebaseFirestore] with offline persistence on (spec cloud-book-sync
 * "Offline Read"); [codec] maps the fields of one entry type. The book
 * mapping is unit-tested in `BookMapperTest`; the listener and write behaviour
 * is covered by `FirestoreEmulatorIT` against the Firestore emulator. The SDK
 * is touched only on first use so building the app graph never opens the cache.
 */
class FirestoreEntriesRemote<D>(
    private val store: PersistentFirestore,
    private val codec: EntryCodec<D>,
    private val tag: String = "FirestoreEntriesRemote"
) : EntriesRemote<D> {

    // Looked up on every use: sign-out terminates the instance and the next sign-in needs a new one.
    private val db get() = store.get()

    override fun observe(collection: String): Flow<List<RemoteEntry<D>>> = callbackFlow {
        val registration = db.collection(collection).addSnapshotListener { snapshot, error ->
            if (snapshot != null) {
                trySend(
                    snapshot.documents.mapNotNull { document ->
                        document.data?.let(codec::decode)?.let { RemoteEntry(document.id, it) }
                    }
                )
            } else {
                // A terminated listener (for example after a sign-out) must not crash the collector.
                Log.w(tag, "Listener on $collection ended", error)
                close()
            }
        }
        awaitClose { registration.remove() }
    }

    override fun set(collection: String, id: String, dto: D, onFailure: (Throwable) -> Unit) {
        db.collection(collection).document(id)
            .set(codec.encode(dto, updatedAt = FieldValue.serverTimestamp()))
            .addOnFailureListener(onFailure)
    }

    override fun delete(collection: String, id: String, onFailure: (Throwable) -> Unit) {
        db.collection(collection).document(id).delete().addOnFailureListener(onFailure)
    }
}

package com.librosleidos.data.firebase

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * The real [ListsRemote]: SDK glue over [FirebaseFirestore], covered by `FirestoreListsEmulatorIT` against
 * the real rules. The instance is looked up on every use, as in [FirestoreBooksRemote].
 */
class FirestoreListsRemote(private val store: PersistentFirestore = PersistentFirestore()) :
    ListsRemote {

    constructor(firestore: () -> FirebaseFirestore) : this(PersistentFirestore(firestore))

    private val db get() = store.get()

    /**
     * A server-sourced read: `UNAVAILABLE` means offline, any other answer (including a rules denial for a
     * list that does not exist yet) means the server was reached.
     */
    override suspend fun requireOnline(listId: String) {
        try {
            db.collection("lists").document(listId).get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code ==
                FirebaseFirestoreException.Code.UNAVAILABLE
            ) {
                throw NeedsConnectionException()
            }
        }
    }

    override fun observeMembershipListIds(uid: String): Flow<List<String>> = callbackFlow {
        val registration = db.collectionGroup("members").whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    trySend(snapshot.documents.mapNotNull { it.reference.parent.parent?.id })
                }
            }
        awaitClose { registration.remove() }
    }

    override fun observeList(listId: String): Flow<SharedList?> = callbackFlow {
        val registration = db.collection("lists").document(listId).addSnapshotListener {
                snapshot,
                _
            ->
            if (snapshot != null) {
                trySend(
                    sharedListOrNull(
                        snapshot.id,
                        snapshot.getString("name"),
                        snapshot.get(ListKindField.KEY)
                    )
                )
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun createList(list: SharedList, creator: Member) {
        val listRef = db.collection("lists").document(list.id)
        db.runBatch { batch ->
            batch.set(
                listRef,
                mapOf(
                    "name" to list.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    ListKindField.KEY to ListKindField.encode(list.kind)
                )
            )
            batch.set(
                listRef.collection("members").document(creator.uid),
                mapOf(
                    "uid" to creator.uid,
                    "displayName" to creator.displayName,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "inviteCode" to null
                )
            )
        }.await()
    }

    override suspend fun members(listId: String): List<Member> =
        db.collection("lists").document(listId).collection("members").get(Source.SERVER).await()
            .documents.mapNotNull { doc ->
                doc.getString("displayName")?.let { Member(doc.id, it) }
            }

    override suspend fun entryIds(listId: String, collection: String): List<String> =
        db.collection("lists").document(listId).collection(collection).get(Source.SERVER).await()
            .documents.map { it.id }

    override suspend fun inviteCodes(listId: String): List<String> =
        db.collection("invites").whereEqualTo("listId", listId).get(Source.SERVER).await()
            .documents.map { it.id }

    override suspend fun deleteDocuments(paths: List<String>) {
        db.runBatch { batch -> paths.forEach { batch.delete(db.document(it)) } }.await()
    }
}

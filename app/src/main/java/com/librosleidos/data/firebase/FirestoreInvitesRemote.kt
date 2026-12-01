package com.librosleidos.data.firebase

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.google.firebase.firestore.Source
import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member
import kotlinx.coroutines.tasks.await

/**
 * The real [InvitesRemote]: SDK glue over [FirebaseFirestore], covered by `FirestoreInvitesEmulatorIT`
 * against the real rules. Offline (`UNAVAILABLE`) becomes [NeedsConnectionException]; a denied or aborted
 * join becomes [InviteRejectedException].
 */
class FirestoreInvitesRemote(private val store: PersistentFirestore = PersistentFirestore()) :
    InvitesRemote {

    constructor(firestore: () -> FirebaseFirestore) : this(PersistentFirestore(firestore))

    private val db get() = store.get()

    override suspend fun requireOnline() {
        try {
            db.collection("invites").document(PROBE).get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == Code.UNAVAILABLE) throw NeedsConnectionException()
        }
    }

    override suspend fun invite(code: String): Invite? =
        db.collection("invites").document(code).get(Source.SERVER).await().data
            ?.let { InviteMapper.fromFields(code, it) }

    override suspend fun isMember(listId: String, uid: String): Boolean =
        db.collectionGroup("members").whereEqualTo("uid", uid).get(Source.SERVER).await()
            .documents.any { it.reference.parent.parent?.id == listId }

    override suspend fun createInvite(invite: Invite, uid: String) {
        db.runBatch { batch ->
            batch.set(db.collection("invites").document(invite.code), InviteMapper.toFields(invite))
            batch.set(
                db.collection("users").document(uid).collection("invites").document(invite.code),
                mapOf("listId" to invite.listId)
            )
        }.await()
    }

    override suspend fun <T> transaction(block: (InviteTransaction) -> T): T = try {
        db.runTransaction { tx ->
            block(
                object : InviteTransaction {
                    override fun invite(code: String): Invite? =
                        tx.get(db.collection("invites").document(code)).data
                            ?.let { InviteMapper.fromFields(code, it) }

                    override fun join(invite: Invite, member: Member) {
                        val inviteRef = db.collection("invites").document(invite.code)
                        tx.update(inviteRef, "uses", invite.uses + 1)
                        tx.set(
                            db.collection("lists").document(invite.listId).collection("members")
                                .document(member.uid),
                            mapOf(
                                "uid" to member.uid,
                                "displayName" to member.displayName,
                                "joinedAt" to FieldValue.serverTimestamp(),
                                "inviteCode" to invite.code
                            )
                        )
                    }
                }
            )
        }.await()
    } catch (e: FirebaseFirestoreException) {
        when (e.code) {
            Code.UNAVAILABLE -> throw NeedsConnectionException()

            Code.ABORTED, Code.PERMISSION_DENIED, Code.FAILED_PRECONDITION ->
                throw InviteRejectedException()

            else -> throw e
        }
    }

    private companion object {
        const val PROBE = "probe"
    }
}

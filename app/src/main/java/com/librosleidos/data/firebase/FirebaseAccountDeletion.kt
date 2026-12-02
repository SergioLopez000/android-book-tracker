package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.port.AccountDeletion
import com.librosleidos.domain.port.AccountDeletionOfflineException
import com.librosleidos.domain.port.ListMembership
import java.time.Clock
import java.time.Duration

/**
 * [AccountDeletion] for the signed-in [uid] over [AccountRemote] and [ListsRemote] (design D1, D8, D12,
 * D14). Every step lists what is left and deletes it, so repeating it after a failure resumes. An invite
 * and its index entry go in one batch: the invite can only be deleted by a member of its list, so a
 * half-done pair could never be finished once the user left the list. The list cascade is reused as is.
 */
class FirebaseAccountDeletion(
    private val account: AccountRemote,
    private val lists: ListsRemote,
    private val uid: String,
    private val reauthenticator: Reauthenticator,
    private val clock: Clock = Clock.systemUTC(),
    private val cascade: ListCascade = ListCascade(lists)
) : AccountDeletion {

    override suspend fun requireOnline() = online { account.requireOnline(uid) }

    override suspend fun hasRecentSignIn(): Boolean = online {
        val signedInAt = account.lastSignInAt()
        signedInAt != null && Duration.between(signedInAt, clock.instant()) <= RECENT_SIGN_IN
    }

    override suspend fun reauthenticate(): AuthResult = reauthenticator.reauthenticate()

    override suspend fun deleteOwnInvites() = online {
        account.ownInviteCodes(uid).forEach { code ->
            val index = "users/$uid/invites/$code"
            lists.deleteDocuments(
                if (account.inviteExists(code)) listOf("invites/$code", index) else listOf(index)
            )
        }
    }

    override suspend fun memberships(): List<ListMembership> = online {
        account.membershipListIds(uid).map { listId ->
            ListMembership(listId, soleMember = lists.members(listId).all { it.uid == uid })
        }
    }

    override suspend fun deleteList(listId: String) = online { cascade.run(listId, uid) }

    override suspend fun leaveList(listId: String) = online {
        lists.requireOnline(listId)
        lists.deleteDocuments(listOf("lists/$listId/members/$uid"))
    }

    override suspend fun deleteUserData() = online {
        account.userDocumentPaths(uid).chunked(ListCascade.MAX_BATCH).forEach {
            lists.deleteDocuments(it)
        }
    }

    override suspend fun deleteAccount() = online { account.deleteUser() }

    private suspend fun <T> online(block: suspend () -> T): T = try {
        block()
    } catch (ignored: NeedsConnectionException) {
        throw AccountDeletionOfflineException()
    }

    private companion object {
        val RECENT_SIGN_IN: Duration = Duration.ofMinutes(5)
    }
}

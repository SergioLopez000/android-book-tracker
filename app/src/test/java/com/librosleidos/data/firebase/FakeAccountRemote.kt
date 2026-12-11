package com.librosleidos.data.firebase

import java.time.Instant

/** [AccountRemote] over the documents of a [FakeListsRemote], so both see the same data. */
class FakeAccountRemote(private val lists: FakeListsRemote) : AccountRemote {
    var online = true
    var lastSignIn: Instant? = null
    var userDeleted = false

    override suspend fun requireOnline(uid: String) {
        if (!online) throw NeedsConnectionException()
    }

    override suspend fun lastSignInAt(): Instant? = lastSignIn

    override suspend fun ownInviteCodes(uid: String): List<String> =
        lists.documentsUnder("users/$uid/invites/").map { it.substringAfterLast('/') }

    override suspend fun inviteExists(code: String): Boolean = lists.hasDocument("invites/$code")

    override suspend fun membershipListIds(uid: String): List<String> =
        lists.documentsUnder("lists/").filter { it.endsWith("/members/$uid") }
            .map { it.split("/")[1] }

    // The same collections as the real remote: one missing there is left behind here too.
    override suspend fun userDocumentPaths(uid: String): List<String> =
        FirestoreAccountRemote.USER_COLLECTIONS.flatMap { lists.documentsUnder("users/$uid/$it/") }

    override suspend fun deleteUser() {
        userDeleted = true
    }
}

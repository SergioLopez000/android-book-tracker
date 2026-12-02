package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [ListsRemote] keyed by document path, so the cascade tests can assert the exact order and
 * size of the batches. [online] simulates the connection; [failOnBatch] makes the n-th batch (1-based)
 * throw once, as a dropped connection would mid-cascade.
 */
class FakeListsRemote : ListsRemote {
    var online = true
    var failOnBatch: Int? = null

    /** Every committed batch, as the document paths it deleted. */
    val batches = mutableListOf<List<String>>()
    val created = mutableListOf<Pair<SharedList, Member>>()

    private val lists = MutableStateFlow<Map<String, SharedList>>(emptyMap())
    private val memberships = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    private val docs = mutableSetOf<String>()
    private val invitesByList = mutableMapOf<String, MutableSet<String>>()
    private val membersByList = mutableMapOf<String, MutableMap<String, Member>>()
    private val booksByList = mutableMapOf<String, MutableSet<String>>()

    fun seedList(
        list: SharedList,
        members: List<Member>,
        books: Int = 0,
        invites: List<String> = emptyList()
    ) {
        lists.value = lists.value + (list.id to list)
        membersByList[list.id] = members.associateBy { it.uid }.toMutableMap()
        members.forEach { addMembership(it.uid, list.id) }
        booksByList[list.id] = (1..books).map { "book$it" }.toMutableSet()
        invitesByList[list.id] = invites.toMutableSet()
        docs += listPath(list.id)
        docs += members.map { memberPath(list.id, it.uid) }
        docs += booksByList.getValue(list.id).map { "lists/${list.id}/books/$it" }
        docs += invites.map { "invites/$it" }
    }

    fun hasDocument(path: String) = path in docs

    /** Adds a document outside any list, such as `users/{uid}/books/{id}`. */
    fun seedDocument(path: String) {
        docs += path
    }

    fun documentsUnder(prefix: String) = docs.filter { it.startsWith(prefix) }.sorted()

    override suspend fun requireOnline(listId: String) {
        if (!online) throw NeedsConnectionException()
    }

    override fun observeMembershipListIds(uid: String): Flow<List<String>> =
        memberships.map { all -> all.filterValues { uid in it }.keys.toList() }

    override fun observeList(listId: String): Flow<SharedList?> = lists.map { it[listId] }

    override suspend fun createList(list: SharedList, creator: Member) {
        created += list to creator
        seedList(list, listOf(creator))
    }

    override suspend fun members(listId: String): List<Member> =
        membersByList[listId].orEmpty().values.toList()

    override suspend fun bookIds(listId: String): List<String> =
        booksByList[listId].orEmpty().toList()

    override suspend fun inviteCodes(listId: String): List<String> =
        invitesByList[listId].orEmpty().toList()

    override suspend fun deleteDocuments(paths: List<String>) {
        if (failOnBatch == batches.size + 1) {
            failOnBatch = null
            throw java.io.IOException("connection dropped")
        }
        batches += paths
        paths.forEach(::remove)
    }

    private fun addMembership(uid: String, listId: String) {
        memberships.value =
            memberships.value + (listId to (memberships.value[listId].orEmpty() + uid))
    }

    private fun remove(path: String) {
        docs -= path
        val parts = path.split("/")
        when {
            parts[0] == "invites" -> invitesByList.values.forEach { it -= parts[1] }

            parts.size == 2 -> lists.value = lists.value - parts[1]

            parts[2] == "books" -> booksByList[parts[1]]?.remove(parts[3])

            parts[2] == "members" -> {
                membersByList[parts[1]]?.remove(parts[3])
                memberships.value =
                    memberships.value +
                    (parts[1] to (memberships.value[parts[1]].orEmpty() - parts[3]))
            }
        }
    }

    companion object {
        fun listPath(listId: String) = "lists/$listId"
        fun memberPath(listId: String, uid: String) = "lists/$listId/members/$uid"
    }
}

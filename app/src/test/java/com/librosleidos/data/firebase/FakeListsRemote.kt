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

    /** The stored list documents as (name, raw kind field), mapped like the real remote reads them. */
    private val lists = MutableStateFlow<Map<String, Pair<String, Any?>>>(emptyMap())
    private val memberships = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    private val docs = mutableSetOf<String>()
    private val invitesByList = mutableMapOf<String, MutableSet<String>>()
    private val membersByList = mutableMapOf<String, MutableMap<String, Member>>()

    /** Entry ids per list and subcollection (`books` or `movies`). */
    private val entriesByList = mutableMapOf<String, MutableMap<String, MutableSet<String>>>()

    fun seedList(
        list: SharedList,
        members: List<Member>,
        books: Int = 0,
        invites: List<String> = emptyList(),
        movies: Int = 0
    ) {
        seedListDocument(list.id, list.name, ListKindField.encode(list.kind))
        membersByList[list.id] = members.associateBy { it.uid }.toMutableMap()
        members.forEach { addMembership(it.uid, list.id) }
        entriesByList[list.id] = mutableMapOf(
            "books" to (1..books).map { "book$it" }.toMutableSet(),
            "movies" to (1..movies).map { "movie$it" }.toMutableSet()
        )
        invitesByList[list.id] = invites.toMutableSet()
        docs += members.map { memberPath(list.id, it.uid) }
        entriesByList.getValue(list.id).forEach { (collection, ids) ->
            docs += ids.map { "lists/${list.id}/$collection/$it" }
        }
        docs += invites.map { "invites/$it" }
    }

    /**
     * Stores a list document with a raw [kind] field (`null` = no field, as the app wrote before movies)
     * and [member] as its only member.
     */
    fun seedRawList(id: String, name: String, kind: Any?, member: Member) {
        seedListDocument(id, name, kind)
        membersByList[id] = mutableMapOf(member.uid to member)
        addMembership(member.uid, id)
        docs += memberPath(id, member.uid)
    }

    private fun seedListDocument(id: String, name: String, kind: Any?) {
        lists.value = lists.value + (id to (name to kind))
        docs += listPath(id)
    }

    fun hasDocument(path: String) = path in docs

    /**
     * Adds a document such as `users/{uid}/books/{id}`; a `lists/{id}/books|movies/{entry}` path is also
     * registered as an entry of that list, so [entryIds] finds it.
     */
    fun seedDocument(path: String) {
        docs += path
        val parts = path.split("/")
        if (parts.size == 4 && parts[0] == "lists" && parts[2] in listOf("books", "movies")) {
            entriesByList.getOrPut(parts[1]) { mutableMapOf() }
                .getOrPut(parts[2]) { mutableSetOf() } += parts[3]
        }
    }

    fun documentsUnder(prefix: String) = docs.filter { it.startsWith(prefix) }.sorted()

    override suspend fun requireOnline(listId: String) {
        if (!online) throw NeedsConnectionException()
    }

    override fun observeMembershipListIds(uid: String): Flow<List<String>> =
        memberships.map { all -> all.filterValues { uid in it }.keys.toList() }

    override fun observeList(listId: String): Flow<SharedList?> = lists.map { all ->
        all[listId]?.let { (name, kind) -> sharedListOrNull(listId, name, kind) }
    }

    override suspend fun createList(list: SharedList, creator: Member) {
        created += list to creator
        seedList(list, listOf(creator))
    }

    override suspend fun members(listId: String): List<Member> =
        membersByList[listId].orEmpty().values.toList()

    override suspend fun entryIds(listId: String, collection: String): List<String> =
        entriesByList[listId]?.get(collection).orEmpty().toList()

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

            parts[2] == "books" || parts[2] == "movies" ->
                entriesByList[parts[1]]?.get(parts[2])?.remove(parts[3])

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

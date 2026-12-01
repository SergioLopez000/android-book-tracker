package com.librosleidos.ui.lists

import com.librosleidos.data.firebase.NeedsConnectionException
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.SharedListRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Controllable [SharedListRepository]: [online] = false makes every write and server read fail. */
class FakeLists(lists: List<SharedList> = emptyList()) : SharedListRepository {
    var online = true
    val calls = mutableListOf<String>()
    val created = mutableListOf<Pair<SharedList, Member>>()
    private val lists = MutableStateFlow(lists)

    private fun requireOnline() {
        if (!online) throw NeedsConnectionException()
    }

    override fun observeLists(): Flow<List<SharedList>> = lists

    override suspend fun createList(list: SharedList, creator: Member) {
        requireOnline()
        created += list to creator
        lists.value += list
    }

    override suspend fun members(listId: String): List<Member> {
        requireOnline()
        return emptyList()
    }

    override suspend fun removeMember(listId: String, uid: String) {
        requireOnline()
        calls += "removeMember:$uid"
    }

    override suspend fun deleteList(listId: String) {
        requireOnline()
        calls += "deleteList:$listId"
        lists.value = lists.value.filter { it.id != listId }
    }
}

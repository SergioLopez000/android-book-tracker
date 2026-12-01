package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.SharedListRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSharedListRepository(var members: List<Member> = emptyList()) : SharedListRepository {
    val created = mutableListOf<Pair<SharedList, Member>>()
    val calls = mutableListOf<String>()

    override fun observeLists(): Flow<List<SharedList>> = MutableStateFlow(created.map { it.first })

    override suspend fun createList(list: SharedList, creator: Member) {
        created += list to creator
    }

    override suspend fun members(listId: String): List<Member> = members

    override suspend fun removeMember(listId: String, uid: String) {
        calls += "removeMember:$listId:$uid"
    }

    override suspend fun deleteList(listId: String) {
        calls += "deleteList:$listId"
    }
}

package com.librosleidos.e2e

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.SharedListRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Test-only [SharedListRepository] kept in memory (spec e2e-testing: Test-Only In-Memory Wiring). The
 * synthetic user sees every list; always online. [booksOf] and [moviesOf] give each list its own in-memory
 * book and movie stores (movies-section design D10).
 */
class InMemorySharedListRepository : SharedListRepository {

    private val lists = MutableStateFlow<List<SharedList>>(emptyList())
    private val members = mutableMapOf<String, List<Member>>()
    private val books = mutableMapOf<String, InMemoryBookRepository>()
    private val movies = mutableMapOf<String, InMemoryEntryRepository<Movie>>()

    override fun observeLists(): Flow<List<SharedList>> = lists

    override suspend fun createList(list: SharedList, creator: Member) {
        members[list.id] = listOf(creator)
        lists.value += list
    }

    override suspend fun members(listId: String): List<Member> = members[listId].orEmpty()

    override suspend fun removeMember(listId: String, uid: String) {
        members[listId] = members(listId).filter { it.uid != uid }
    }

    override suspend fun deleteList(listId: String) {
        members.remove(listId)
        books.remove(listId)
        movies.remove(listId)
        lists.value = lists.value.filter { it.id != listId }
    }

    /** Adds a member directly, standing in for the join flow that arrives with invites. */
    fun addMember(listId: String, member: Member) {
        members[listId] = members[listId].orEmpty() + member
    }

    fun booksOf(listId: String): InMemoryBookRepository = books.getOrPut(listId) {
        InMemoryBookRepository()
    }

    fun moviesOf(listId: String): InMemoryEntryRepository<Movie> = movies.getOrPut(listId) {
        InMemoryEntryRepository()
    }
}

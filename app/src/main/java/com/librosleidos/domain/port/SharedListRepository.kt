package com.librosleidos.domain.port

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import kotlinx.coroutines.flow.Flow

/**
 * Persistence port for shared lists (design D1). Implemented against Firestore in slice 4b.
 * Everything here needs a connection except [observeLists], which serves the cache offline.
 */
interface SharedListRepository {
    /** The lists the signed-in user is a member of. */
    fun observeLists(): Flow<List<SharedList>>

    /** Creates the list and the creator's member entry together, atomically (spec: Create List). */
    suspend fun createList(list: SharedList, creator: Member)

    suspend fun members(listId: String): List<Member>

    /** Deletes one member entry. Never use it for the last member: use [deleteList] (design D8). */
    suspend fun removeMember(listId: String, uid: String)

    /**
     * The list cascade: books, movies, invites, other members, the list, then the caller's own entry
     * (design D8; movies-section design D10).
     */
    suspend fun deleteList(listId: String)
}

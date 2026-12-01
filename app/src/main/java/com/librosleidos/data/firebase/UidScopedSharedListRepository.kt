package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.SharedListRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * [SharedListRepository] that follows the signed-in user (design D5, as [UidScopedBookRepository] does for
 * books): reads re-subscribe on every auth change and writes go to the user signed in right now.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UidScopedSharedListRepository(
    private val authState: Flow<AuthState>,
    private val repositoryFor: (uid: String) -> SharedListRepository
) : SharedListRepository {

    override fun observeLists(): Flow<List<SharedList>> = authState.flatMapLatest { state ->
        when (state) {
            is AuthState.SignedIn -> repositoryFor(state.uid).observeLists()
            AuthState.SignedOut -> flowOf(emptyList())
        }
    }

    override suspend fun createList(list: SharedList, creator: Member) =
        signedIn().createList(list, creator)

    override suspend fun members(listId: String): List<Member> = signedIn().members(listId)

    override suspend fun removeMember(listId: String, uid: String) =
        signedIn().removeMember(listId, uid)

    override suspend fun deleteList(listId: String) = signedIn().deleteList(listId)

    private suspend fun signedIn(): SharedListRepository = when (val state = authState.first()) {
        is AuthState.SignedIn -> repositoryFor(state.uid)
        AuthState.SignedOut -> error("No signed-in user for shared lists")
    }
}

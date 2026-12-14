package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.BookRepository
import com.librosleidos.domain.port.MovieRepository
import com.librosleidos.domain.port.SharedListRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * [SharedListRepository] for the signed-in [uid] over [ListsRemote] (design D1, D7, D8). Only
 * [observeLists] works offline. [removeMember] must not remove the last member: the use case routes that
 * to [deleteList], the cascade. Two members leaving at once can both see someone else remain and leave an
 * empty list behind; nobody can reach it, and that orphan is accepted (design D8).
 */
class FirestoreSharedListRepository(
    private val remote: ListsRemote,
    private val booksRemote: BooksRemote,
    private val uid: String,
    private val moviesRemote: EntriesRemote<MovieDto> =
        FirestoreMoviesRemote(PersistentFirestore()),
    private val cascade: ListCascade = ListCascade(remote)
) : SharedListRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeLists(): Flow<List<SharedList>> =
        remote.observeMembershipListIds(uid).flatMapLatest { ids ->
            if (ids.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(ids.map { remote.observeList(it) }) { lists -> lists.filterNotNull() }
            }
        }

    override suspend fun createList(list: SharedList, creator: Member) {
        remote.requireOnline(list.id)
        remote.createList(list, creator)
    }

    override suspend fun members(listId: String): List<Member> {
        remote.requireOnline(listId)
        return remote.members(listId)
    }

    override suspend fun removeMember(listId: String, uid: String) {
        remote.requireOnline(listId)
        remote.deleteDocuments(listOf("lists/$listId/members/$uid"))
    }

    override suspend fun deleteList(listId: String) = cascade.run(listId, uid)

    /** The books of [listId]: the personal-book repository over `lists/{listId}/books` (design D12). */
    fun bookRepositoryFor(listId: String): BookRepository =
        FirestoreBookRepository(booksRemote, "lists/$listId/books")

    /** The movie copies of [listId], over `lists/{listId}/movies` (movies-section design D6). */
    fun movieRepositoryFor(listId: String): MovieRepository =
        FirestoreMovieRepository(moviesRemote, "lists/$listId/movies")
}

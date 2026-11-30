package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.port.BookRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * [BookRepository] that follows the signed-in user (design D5). Reads
 * re-subscribe to [repositoryFor] the current uid on every auth change, so a
 * user switch never shows the previous user's books; signed out there are none.
 * Writes go to the user signed in right now and fail loudly if there is none.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UidScopedBookRepository(
    private val authState: Flow<AuthState>,
    private val repositoryFor: (uid: String) -> BookRepository
) : BookRepository {

    override fun observeBooks(
        sort: BookSort,
        minRating: Float,
        fromEpochDay: Long?
    ): Flow<List<Book>> = authState.flatMapLatest { state ->
        when (state) {
            is AuthState.SignedIn -> {
                val books = repositoryFor(state.uid)
                books.observeBooks(sort, minRating, fromEpochDay)
            }

            AuthState.SignedOut -> flowOf(emptyList())
        }
    }

    override suspend fun findById(id: String): Book? = when (val state = authState.first()) {
        is AuthState.SignedIn -> repositoryFor(state.uid).findById(id)
        AuthState.SignedOut -> null
    }

    override suspend fun save(book: Book) = signedInRepository().save(book)

    override suspend fun delete(id: String) = signedInRepository().delete(id)

    private suspend fun signedInRepository(): BookRepository =
        when (val state = authState.first()) {
            is AuthState.SignedIn -> repositoryFor(state.uid)
            AuthState.SignedOut -> error("No signed-in user to store books for")
        }
}

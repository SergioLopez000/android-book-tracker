package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.port.EntryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * [EntryRepository] that follows the signed-in user (design D5,
 * movies-section design D5). Reads re-subscribe to [repositoryFor] the current
 * uid on every auth change, so a user switch never shows the previous user's
 * entries; signed out there are none. Writes go to the user signed in right
 * now and fail loudly if there is none.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UidScopedEntryRepository<T : LoggedEntry>(
    private val authState: Flow<AuthState>,
    private val repositoryFor: (uid: String) -> EntryRepository<T>
) : EntryRepository<T> {

    override fun observe(
        sort: BookSort,
        minRating: Int?,
        fromEpochDay: Long?,
        status: EntryStatus
    ): Flow<List<T>> = authState.flatMapLatest { state ->
        when (state) {
            is AuthState.SignedIn -> {
                val entries = repositoryFor(state.uid)
                entries.observe(sort, minRating, fromEpochDay, status)
            }

            AuthState.SignedOut -> flowOf(emptyList())
        }
    }

    override suspend fun findById(id: String): T? = when (val state = authState.first()) {
        is AuthState.SignedIn -> repositoryFor(state.uid).findById(id)
        AuthState.SignedOut -> null
    }

    override suspend fun save(entry: T) = signedInRepository().save(entry)

    override suspend fun delete(id: String) = signedInRepository().delete(id)

    private suspend fun signedInRepository(): EntryRepository<T> =
        when (val state = authState.first()) {
            is AuthState.SignedIn -> repositoryFor(state.uid)
            AuthState.SignedOut -> error("No signed-in user to store entries for")
        }
}

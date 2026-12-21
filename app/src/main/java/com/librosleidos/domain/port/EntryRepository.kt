package com.librosleidos.domain.port

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.LoggedEntry
import kotlinx.coroutines.flow.Flow

/**
 * Persistence port for one section's [LoggedEntry]s (movies-section design
 * D4): books and movies share it through [BookRepository] and the movie alias.
 * Entries are identified by client-generated String ids, so [save] returns
 * nothing: the caller already knows the id, and a write must not wait on any
 * store.
 *
 * `fromEpochDay` is a nullable lower bound over [LoggedEntry.loggedOn] —
 * `null` means no date-range constraint ("histórico"). `minRating` is a
 * minimum on the 1–10 scale: `null` keeps every entry, and any minimum hides
 * unrated entries.
 *
 * want-to-read design D3: [observe] returns only the entries of `status`, and
 * its default [EntryStatus.FINISHED] keeps the meaning of every existing
 * caller (the finished library). [findById] returns an entry of any status.
 */
interface EntryRepository<T : LoggedEntry> {
    fun observe(
        sort: BookSort,
        minRating: Int?,
        fromEpochDay: Long?,
        status: EntryStatus = EntryStatus.FINISHED
    ): Flow<List<T>>
    suspend fun findById(id: String): T?
    suspend fun save(entry: T)
    suspend fun delete(id: String)
}

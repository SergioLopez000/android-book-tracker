package com.librosleidos.e2e

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.filterAndSort
import com.librosleidos.domain.port.EntryRepository
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Test-only [EntryRepository] kept in memory (spec e2e-testing: Test-Only
 * In-Memory Wiring; movies-section design D5). A fresh process starts empty,
 * which is how the e2e suite resets its data. Sort and filter reuse
 * [filterAndSort] (design D3).
 *
 * want-to-read task 2b.4 (design D6): a wishlist [Book] or [Movie] saved
 * with `addedAt == null` is stamped with the [clock]'s current instant,
 * standing in for the server-timestamp marker; a given `addedAt` is kept and
 * nothing else changes, so the e2e build has a real date-added order.
 */
class InMemoryEntryRepository<T : LoggedEntry>(private val clock: Clock = Clock.systemUTC()) :
    EntryRepository<T> {

    private val entries = MutableStateFlow<List<T>>(emptyList())

    override fun observe(
        sort: BookSort,
        minRating: Int?,
        fromEpochDay: Long?,
        status: EntryStatus
    ): Flow<List<T>> = entries.map { current ->
        filterAndSort(current, sort, minRating, fromEpochDay, status)
    }

    override suspend fun findById(id: String): T? = entries.value.find { it.id == id }

    override suspend fun save(entry: T) {
        entries.value = entries.value.filter { it.id != entry.id } + stamped(entry)
    }

    override suspend fun delete(id: String) {
        entries.value = entries.value.filter { it.id != id }
    }

    /** Forgets every entry, as clearing the real cache does on sign-out. */
    fun clear() {
        entries.value = emptyList()
    }

    // Each branch copies the same type it matched, so the cast back to T is safe.
    @Suppress("UNCHECKED_CAST")
    private fun stamped(entry: T): T {
        if (entry.status != EntryStatus.WISHLIST || entry.addedAt != null) return entry
        val now: Instant = clock.instant()
        return when (entry) {
            is Book -> entry.copy(addedAt = now) as T
            is Movie -> entry.copy(addedAt = now) as T
            else -> entry
        }
    }
}

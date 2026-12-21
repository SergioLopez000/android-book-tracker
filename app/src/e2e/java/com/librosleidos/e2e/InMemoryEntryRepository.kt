package com.librosleidos.e2e

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.filterAndSort
import com.librosleidos.domain.port.EntryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Test-only [EntryRepository] kept in memory (spec e2e-testing: Test-Only
 * In-Memory Wiring; movies-section design D5). A fresh process starts empty,
 * which is how the e2e suite resets its data. Sort and filter reuse
 * [filterAndSort] (design D3).
 */
class InMemoryEntryRepository<T : LoggedEntry> : EntryRepository<T> {

    private val entries = MutableStateFlow<List<T>>(emptyList())

    override fun observe(
        sort: BookSort,
        minRating: Int?,
        fromEpochDay: Long?,
        status: EntryStatus
    ): Flow<List<T>> = entries.map { current ->
        filterAndSort(current.filter { it.status == status }, sort, minRating, fromEpochDay)
    }

    override suspend fun findById(id: String): T? = entries.value.find { it.id == id }

    override suspend fun save(entry: T) {
        entries.value = entries.value.filter { it.id != entry.id } + entry
    }

    override suspend fun delete(id: String) {
        entries.value = entries.value.filter { it.id != id }
    }

    /** Forgets every entry, as clearing the real cache does on sign-out. */
    fun clear() {
        entries.value = emptyList()
    }
}

package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.filterAndSort
import com.librosleidos.domain.port.BookRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [BookRepository] test double shared by the domain use-case
 * tests (design: pure JVM, no Android). Ids are client-generated, so the
 * fake never assigns one: it stores whatever book it is given.
 */
class FakeBookRepository(seed: List<Book> = emptyList()) : BookRepository {

    private val books = MutableStateFlow(seed)

    var lastRequestedSort: BookSort? = null
        private set
    var lastRequestedMinRating: Int? = null
        private set
    var lastRequestedFromEpochDay: Long? = null
        private set
    var lastRequestedStatus: EntryStatus? = null
        private set
    var lastDeletedId: String? = null
        private set
    var saveCount: Int = 0
        private set

    override fun observe(
        sort: BookSort,
        minRating: Int?,
        fromEpochDay: Long?,
        status: EntryStatus
    ): Flow<List<Book>> {
        lastRequestedSort = sort
        lastRequestedMinRating = minRating
        lastRequestedFromEpochDay = fromEpochDay
        lastRequestedStatus = status
        return books.map { current ->
            filterAndSort(current, sort, minRating, fromEpochDay, status)
        }
    }

    override suspend fun findById(id: String): Book? = books.value.find { it.id == id }

    override suspend fun save(entry: Book) {
        saveCount++
        books.value = books.value.filter { it.id != entry.id } + entry
    }

    override suspend fun delete(id: String) {
        lastDeletedId = id
        books.value = books.value.filter { it.id != id }
    }
}

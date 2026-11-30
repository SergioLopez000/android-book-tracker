package com.librosleidos.e2e

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.filterAndSort
import com.librosleidos.domain.port.BookRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Test-only [BookRepository] kept in memory (spec e2e-testing: Test-Only
 * In-Memory Wiring). A fresh process starts empty, which is how the e2e suite
 * resets its data. Sort and filter reuse [filterAndSort] (design D3).
 */
class InMemoryBookRepository : BookRepository {

    private val books = MutableStateFlow<List<Book>>(emptyList())

    override fun observeBooks(
        sort: BookSort,
        minRating: Float,
        fromEpochDay: Long?
    ): Flow<List<Book>> =
        books.map { current -> filterAndSort(current, sort, minRating, fromEpochDay) }

    override suspend fun findById(id: String): Book? = books.value.find { it.id == id }

    override suspend fun save(book: Book) {
        books.value = books.value.filter { it.id != book.id } + book
    }

    override suspend fun delete(id: String) {
        books.value = books.value.filter { it.id != id }
    }

    /** Forgets every book, as clearing the real cache does on sign-out. */
    fun clear() {
        books.value = emptyList()
    }
}

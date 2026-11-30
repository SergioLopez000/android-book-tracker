package com.librosleidos.data.local

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.filterAndSort
import com.librosleidos.domain.port.BookRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * [BookRepository] adapter backed by Room (design: Interfaces / Contracts).
 * Reads every row and delegates filtering and the deterministic sort to the
 * pure `filterAndSort` (design D3).
 */
class BookRepositoryImpl(private val dao: BookDao) : BookRepository {

    override fun observeBooks(
        sort: BookSort,
        minRating: Float,
        fromEpochDay: Long?
    ): Flow<List<Book>> = dao.observeAll().map { entities ->
        filterAndSort(entities.map { it.toDomain() }, sort, minRating, fromEpochDay)
    }

    override suspend fun findById(id: String): Book? = dao.findById(id)?.toDomain()

    override suspend fun save(book: Book) = dao.upsert(book.toEntity())

    override suspend fun delete(id: String) = dao.deleteById(id)
}

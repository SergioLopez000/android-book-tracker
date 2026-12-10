package com.librosleidos.domain.port

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import kotlinx.coroutines.flow.Flow

/**
 * Persistence port for [Book]s (design: Interfaces / Contracts). Books are
 * identified by client-generated String ids, so [save] returns nothing: the
 * caller already knows the id, and a write must not wait on any store.
 * Implemented by `data/firebase/FirestoreBookRepository` against Firestore.
 *
 * Task 4.3 (design D8): `fromEpochDay` is a nullable lower bound over
 * `dateFinished` — `null` means no date-range constraint ("histórico").
 * `minRating` is a minimum on the 1–10 scale (design D3): `null` keeps every
 * book, and any minimum hides unrated books.
 */
interface BookRepository {
    fun observeBooks(sort: BookSort, minRating: Int?, fromEpochDay: Long?): Flow<List<Book>>
    suspend fun findById(id: String): Book?
    suspend fun save(book: Book)
    suspend fun delete(id: String)
}

package com.librosleidos.data.firebase

import android.util.Log
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.filterAndSort
import com.librosleidos.domain.port.BookRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * [BookRepository] over one Firestore collection (design D1, D3, D4). It reads
 * the whole collection through a single listener and delegates filtering and
 * sorting to the pure `filterAndSort`, so offline and online results match.
 * Writes are fire-and-forget: [save] and [delete] return at once, and a later
 * rejection goes to [onWriteFailed] (the book id and the error) instead of
 * throwing into a caller that has long since moved on.
 */
class FirestoreBookRepository(
    private val remote: BooksRemote,
    private val collection: String,
    private val onWriteFailed: (id: String, error: Throwable) -> Unit = ::logWriteFailure
) : BookRepository {

    override fun observeBooks(
        sort: BookSort,
        minRating: Float,
        fromEpochDay: Long?
    ): Flow<List<Book>> = observeAll().map { filterAndSort(it, sort, minRating, fromEpochDay) }

    override suspend fun findById(id: String): Book? = observeAll().first().find { it.id == id }

    override suspend fun save(book: Book) =
        remote.set(collection, book.id, book.toDto()) { onWriteFailed(book.id, it) }

    override suspend fun delete(id: String) =
        remote.delete(collection, id) { onWriteFailed(id, it) }

    private fun observeAll(): Flow<List<Book>> =
        remote.observe(collection).map { documents -> documents.mapNotNull { it.toBookOrNull() } }
}

/** A stored rating outside the domain's range (a tampered document) skips the book. */
private fun RemoteBook.toBookOrNull(): Book? = try {
    dto.toDomain(id)
} catch (_: IllegalArgumentException) {
    null
}

private fun logWriteFailure(id: String, error: Throwable) {
    Log.w("FirestoreBookRepository", "Write of book $id was rejected", error)
}

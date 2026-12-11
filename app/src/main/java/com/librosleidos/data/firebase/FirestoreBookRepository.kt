package com.librosleidos.data.firebase

import android.util.Log
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.port.BookRepository

/**
 * [BookRepository] over one Firestore collection (design D1, D3, D4): the
 * book [FirestoreEntryRepository] (movies-section design D5). It reads the
 * whole collection through a single listener and delegates filtering and
 * sorting to the pure `filterAndSort`. Writes are fire-and-forget, and a later
 * rejection goes to [onWriteFailed] (the book id and the error). A stored
 * rating outside the domain's range (a tampered document) skips the book.
 */
@Suppress("FunctionName", "FunctionNaming")
fun FirestoreBookRepository(
    remote: BooksRemote,
    collection: String,
    onWriteFailed: (id: String, error: Throwable) -> Unit = ::logWriteFailure
): BookRepository = FirestoreEntryRepository(
    remote = remote,
    collection = collection,
    toDto = Book::toDto,
    toDomain = { dto, id -> dto.toDomain(id) },
    onWriteFailed = onWriteFailed
)

private fun logWriteFailure(id: String, error: Throwable) {
    Log.w("FirestoreBookRepository", "Write of book $id was rejected", error)
}

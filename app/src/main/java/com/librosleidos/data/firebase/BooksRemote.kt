package com.librosleidos.data.firebase

/** A stored book: the document id plus its fields (movies-section design D5). */
typealias RemoteBook = RemoteEntry<BookDto>

/**
 * Thin seam over the Firestore SDK for a collection of books (design D1), the
 * book [EntriesRemote] (movies-section design D5). [collection] is the full
 * collection path, for example `users/{uid}/books`.
 */
typealias BooksRemote = EntriesRemote<BookDto>

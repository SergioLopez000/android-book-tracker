package com.librosleidos.data.firebase

import com.librosleidos.domain.model.Book

/**
 * [com.librosleidos.domain.port.BookRepository] that follows the signed-in
 * user (design D5): the book [UidScopedEntryRepository] (movies-section design
 * D5). A user switch never shows the previous user's books; signed out there
 * are none, and writes fail loudly.
 */
typealias UidScopedBookRepository = UidScopedEntryRepository<Book>

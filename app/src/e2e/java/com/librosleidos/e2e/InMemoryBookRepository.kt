package com.librosleidos.e2e

import com.librosleidos.domain.model.Book

/**
 * Test-only [com.librosleidos.domain.port.BookRepository] kept in memory
 * (spec e2e-testing: Test-Only In-Memory Wiring): the book
 * [InMemoryEntryRepository] (movies-section design D5). `clear()` forgets
 * every book, as clearing the real cache does on sign-out.
 */
typealias InMemoryBookRepository = InMemoryEntryRepository<Book>

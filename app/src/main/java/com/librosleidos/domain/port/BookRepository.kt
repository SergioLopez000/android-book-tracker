package com.librosleidos.domain.port

import com.librosleidos.domain.model.Book

/**
 * Persistence port for [Book]s (design: Interfaces / Contracts), the book
 * [EntryRepository] (movies-section design D4). Implemented by
 * `data/firebase/FirestoreBookRepository` against Firestore.
 *
 * Task 4.3 (design D8): `fromEpochDay` is a nullable lower bound over
 * `dateFinished` — `null` means no date-range constraint ("histórico").
 * `minRating` is a minimum on the 1–10 scale (design D3): `null` keeps every
 * book, and any minimum hides unrated books.
 */
typealias BookRepository = EntryRepository<Book>

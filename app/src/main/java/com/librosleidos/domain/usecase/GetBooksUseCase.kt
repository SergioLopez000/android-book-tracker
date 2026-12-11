package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Book

/**
 * Task 2.5 / 4.2: the book list read with sort, minimum rating and date range
 * (spec: "List Read Books"), the book [GetEntriesUseCase] (movies-section
 * design D4). `GetBooksUseCase(repository)` and
 * `GetBooksUseCase(repository, clock)` keep compiling.
 */
typealias GetBooksUseCase = GetEntriesUseCase<Book>

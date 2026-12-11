package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Book

/**
 * Task 2.5 (design: not-found returns null): the book [GetEntryByIdUseCase]
 * (movies-section design D4).
 */
typealias GetBookByIdUseCase = GetEntryByIdUseCase<Book>

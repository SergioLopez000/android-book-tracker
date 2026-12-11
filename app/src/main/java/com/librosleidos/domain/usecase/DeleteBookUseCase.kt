package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Book

/**
 * Task 2.6 (design: delegates delete by id): the book [DeleteEntryUseCase]
 * (movies-section design D4). Spec: "Delete Book Entry".
 */
typealias DeleteBookUseCase = DeleteEntryUseCase<Book>

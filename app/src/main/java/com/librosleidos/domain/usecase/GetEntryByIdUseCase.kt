package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.port.EntryRepository

/**
 * Task 2.5 (design: not-found returns null), generic over every
 * [LoggedEntry] (movies-section design D4).
 */
class GetEntryByIdUseCase<T : LoggedEntry>(private val repository: EntryRepository<T>) {
    suspend operator fun invoke(id: String): T? = repository.findById(id)
}

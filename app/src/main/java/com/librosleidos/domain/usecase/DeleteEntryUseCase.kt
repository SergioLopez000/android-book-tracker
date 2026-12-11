package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.port.EntryRepository

/**
 * Task 2.6 (design: delegates delete by id), generic over every
 * [LoggedEntry] (movies-section design D4). Spec: "Delete Book Entry".
 */
class DeleteEntryUseCase<T : LoggedEntry>(private val repository: EntryRepository<T>) {
    suspend operator fun invoke(id: String) = repository.delete(id)
}

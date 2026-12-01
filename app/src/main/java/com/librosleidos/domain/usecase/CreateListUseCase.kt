package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.port.SharedListRepository
import java.util.UUID

sealed interface CreateListOutcome {
    data class Created(val id: String) : CreateListOutcome
    data class Rejected(val reason: CreateListRejection) : CreateListOutcome
}

enum class CreateListRejection { BLANK_NAME, NAME_TOO_LONG }

/** Spec shared-book-lists "Create List": a trimmed name of 1 to 100 characters; the creator is the first member. */
class CreateListUseCase(
    private val repository: SharedListRepository,
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {
    suspend operator fun invoke(name: String, creator: Member): CreateListOutcome {
        val trimmed = name.trim()
        val rejection = when {
            trimmed.isEmpty() -> CreateListRejection.BLANK_NAME
            trimmed.length > MAX_NAME_LENGTH -> CreateListRejection.NAME_TOO_LONG
            else -> null
        }
        if (rejection != null) return CreateListOutcome.Rejected(rejection)
        val list = SharedList(id = newId(), name = trimmed)
        repository.createList(list, creator)
        return CreateListOutcome.Created(list.id)
    }

    private companion object {
        const val MAX_NAME_LENGTH = 100
    }
}

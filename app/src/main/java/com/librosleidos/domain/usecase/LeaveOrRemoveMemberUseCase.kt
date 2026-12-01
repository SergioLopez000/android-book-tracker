package com.librosleidos.domain.usecase

import com.librosleidos.domain.port.SharedListRepository

/**
 * Spec shared-book-lists "Remove Member" and "Delete List"; design D8. Any member may remove any member
 * (including themselves). When nobody would remain, the list cascade runs instead of a lone removal.
 */
class LeaveOrRemoveMemberUseCase(private val repository: SharedListRepository) {
    suspend operator fun invoke(listId: String, uid: String) {
        val remaining = repository.members(listId).filter { it.uid != uid }
        if (remaining.isEmpty()) {
            repository.deleteList(listId)
        } else {
            repository.removeMember(listId, uid)
        }
    }
}

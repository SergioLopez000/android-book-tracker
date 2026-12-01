package com.librosleidos.ui.lists

import com.librosleidos.domain.model.SharedList

/** State of the lists screen. [message] is a one-line notice (offline, failure) cleared by the next action. */
data class ListsUiState(
    val lists: List<SharedList> = emptyList(),
    val isLoading: Boolean = true,
    val showCreateDialog: Boolean = false,
    val createError: String? = null,
    val pendingDeleteId: String? = null,
    val message: String? = null
)

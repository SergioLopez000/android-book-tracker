package com.librosleidos.ui.lists

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.Member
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

/** State of one list: [selfUid] marks the signed-in member, [left] is set once the user left the list. */
data class ListDetailUiState(
    val name: String = "",
    val members: List<Member> = emptyList(),
    val books: List<Book> = emptyList(),
    val personalBooks: List<Book> = emptyList(),
    val showCopyPicker: Boolean = false,
    val selfUid: String? = null,
    val message: String? = null,
    val left: Boolean = false
)

package com.librosleidos.ui.lists

import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import java.time.Instant

/** State of the lists screen. [createKind] is the kind chosen in the create dialog. [message] is a one-line notice (offline, failure) cleared by the next action. */
data class ListsUiState(
    val lists: List<SharedList> = emptyList(),
    val isLoading: Boolean = true,
    val showCreateDialog: Boolean = false,
    val createError: String? = null,
    val createKind: ListKind = ListKind.BOOKS,
    val pendingDeleteId: String? = null,
    val message: String? = null
)

/**
 * State of one list of [T] entries (books or movies): [selfUid] marks the signed-in member, [left] is set
 * once the user left the list. [isSearchActive] is true while the search query is not blank; [entries] then
 * holds only the matches. [personalEntries] feed the copy picker.
 */
data class ListDetailUiState<T : LoggedEntry>(
    val name: String = "",
    val members: List<Member> = emptyList(),
    val entries: List<T> = emptyList(),
    val personalEntries: List<T> = emptyList(),
    val showCopyPicker: Boolean = false,
    val selfUid: String? = null,
    val message: String? = null,
    val left: Boolean = false,
    val isSearchActive: Boolean = false
)

/** State of the invite screen: the freshly issued [code] and when it [expiresAt], or a [message] on failure. */
data class InviteUiState(
    val code: String? = null,
    val expiresAt: Instant? = null,
    val isLoading: Boolean = true,
    val message: String? = null
)

/** State of the join screen: [joinedListId] is set once the user is in the list (also when already a member). */
data class JoinUiState(
    val code: String = "",
    val isJoining: Boolean = false,
    val message: String? = null,
    val joinedListId: String? = null
)

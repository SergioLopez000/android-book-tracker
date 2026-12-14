package com.librosleidos.ui.lists

import com.librosleidos.ui.components.SearchTags

/** User-facing notices of the lists screens. */
object ListsMessages {
    /** Shown when a list operation fails because the device is offline (spec "Offline Behavior of Lists"). */
    const val NEEDS_CONNECTION = "This needs a connection. Try again when you are online."

    /** Shown when an operation fails for any other reason. */
    const val GENERIC_ERROR = "Something went wrong. Please try again."

    /** Join outcomes (spec "Invite Codes"): one distinct message per failure. */
    const val INVITE_MALFORMED = "Enter the 12-character code from the invite."
    const val INVITE_UNKNOWN = "That invite code does not exist."
    const val INVITE_EXPIRED = "This invite has expired."
    const val INVITE_EXHAUSTED = "This invite has no uses left."
    const val INVITE_NO_LONGER_VALID = "This invite is no longer valid"
    const val JOIN_NEEDS_CONNECTION = "Joining needs a connection"
}

/** Stable test tags for the lists screens (`<screen>_<element>[_<id>]`, snake_case). */
object ListsTags {
    /** Entry point on the book list. */
    const val OPEN_BUTTON = "lists_open_button"
    const val CREATE_BUTTON = "lists_create_button"
    const val EMPTY_STATE = "lists_empty_state"
    const val SECTION_BOOKS = "lists_section_books"
    const val SECTION_MOVIES = "lists_section_movies"
    const val CREATE_KIND_BOOKS = "lists_create_kind_books"
    const val CREATE_KIND_MOVIES = "lists_create_kind_movies"
    const val MESSAGE = "lists_message"
    const val CREATE_DIALOG = "lists_create_dialog"
    const val CREATE_NAME_FIELD = "lists_create_name_field"
    const val CREATE_CONFIRM_BUTTON = "lists_create_confirm_button"
    const val CREATE_CANCEL_BUTTON = "lists_create_cancel_button"
    const val DELETE_DIALOG = "lists_delete_dialog"
    const val DELETE_CONFIRM_BUTTON = "lists_delete_confirm_button"
    const val DELETE_CANCEL_BUTTON = "lists_delete_cancel_button"
    const val ADD_BOOK_BUTTON = "list_detail_add_book_button"
    const val ADD_MOVIE_BUTTON = "list_detail_add_movie_button"
    const val LOADING = "list_detail_loading"
    const val UNAVAILABLE = "list_detail_unavailable"
    const val COPY_BUTTON = "list_detail_copy_button"
    const val COPY_DIALOG = "list_detail_copy_dialog"
    const val INVITE_BUTTON = "list_detail_invite_button"
    const val JOIN_BUTTON = "lists_join_button"
    const val INVITE_CODE = "invite_code"
    const val INVITE_EXPIRY = "invite_expiry"
    const val INVITE_COPY_BUTTON = "invite_copy_button"
    const val INVITE_SHARE_BUTTON = "invite_share_button"
    const val INVITE_RETRY_BUTTON = "invite_retry_button"
    const val INVITE_MESSAGE = "invite_message"
    const val JOIN_CODE_FIELD = "join_code_field"
    const val JOIN_CONFIRM_BUTTON = "join_confirm_button"
    const val JOIN_MESSAGE = "join_message"
    const val SEARCH_BUTTON = "list_detail_search_button"
    const val SEARCH_FIELD = "list_detail_search_field"
    const val SEARCH_CLOSE_BUTTON = "list_detail_search_close_button"
    const val SEARCH_EMPTY = "list_detail_search_empty"

    /** The top-bar search tags of the list detail (design D11). */
    val SEARCH = SearchTags(
        button = SEARCH_BUTTON,
        field = SEARCH_FIELD,
        closeButton = SEARCH_CLOSE_BUTTON
    )

    fun item(id: String): String = "lists_item_$id"

    fun deleteButton(id: String): String = "lists_delete_button_$id"

    fun removeMember(uid: String): String = "list_detail_remove_member_$uid"

    fun book(id: String): String = "list_detail_book_$id"

    fun bookRating(id: String): String = "list_detail_book_rating_$id"

    fun movie(id: String): String = "list_detail_movie_$id"

    fun movieRating(id: String): String = "list_detail_movie_rating_$id"

    fun copyItem(id: String): String = "list_detail_copy_item_$id"
}

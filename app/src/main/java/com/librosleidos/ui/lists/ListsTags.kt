package com.librosleidos.ui.lists

/** User-facing notices of the lists screens. */
object ListsMessages {
    /** Shown when a list operation fails because the device is offline (spec "Offline Behavior of Lists"). */
    const val NEEDS_CONNECTION = "This needs a connection. Try again when you are online."

    /** Shown when an operation fails for any other reason. */
    const val GENERIC_ERROR = "Something went wrong. Please try again."
}

/** Stable test tags for the lists screens (`<screen>_<element>[_<id>]`, snake_case). */
object ListsTags {
    /** Entry point on the book list. */
    const val OPEN_BUTTON = "lists_open_button"
    const val CREATE_BUTTON = "lists_create_button"
    const val EMPTY_STATE = "lists_empty_state"
    const val MESSAGE = "lists_message"
    const val CREATE_DIALOG = "lists_create_dialog"
    const val CREATE_NAME_FIELD = "lists_create_name_field"
    const val CREATE_CONFIRM_BUTTON = "lists_create_confirm_button"
    const val CREATE_CANCEL_BUTTON = "lists_create_cancel_button"
    const val DELETE_DIALOG = "lists_delete_dialog"
    const val DELETE_CONFIRM_BUTTON = "lists_delete_confirm_button"
    const val DELETE_CANCEL_BUTTON = "lists_delete_cancel_button"
    const val ADD_BOOK_BUTTON = "list_detail_add_book_button"
    const val COPY_BUTTON = "list_detail_copy_button"
    const val COPY_DIALOG = "list_detail_copy_dialog"

    fun item(id: String): String = "lists_item_$id"

    fun deleteButton(id: String): String = "lists_delete_button_$id"

    fun removeMember(uid: String): String = "list_detail_remove_member_$uid"

    fun book(id: String): String = "list_detail_book_$id"

    fun copyItem(id: String): String = "list_detail_copy_item_$id"
}

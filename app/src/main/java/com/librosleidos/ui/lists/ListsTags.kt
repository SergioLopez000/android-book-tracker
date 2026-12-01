package com.librosleidos.ui.lists

/** User-facing notices of the lists overview. */
object ListsMessages {
    /** Shown when a list operation fails because the device is offline (spec "Offline Behavior of Lists"). */
    const val NEEDS_CONNECTION = "This needs a connection. Try again when you are online."
}

/** Stable test tags for the lists overview (`<screen>_<element>[_<id>]`, snake_case). */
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

    fun item(id: String): String = "lists_item_$id"

    fun deleteButton(id: String): String = "lists_delete_button_$id"
}

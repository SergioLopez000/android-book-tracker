package com.librosleidos.ui.edit

/**
 * Stable test tags for the book edit screen (`<screen>_<element>[_<id>]`,
 * snake_case). Shared by the screen and, through `e2e/src/pages/tags.ts`, the
 * Appium suite. Renaming a tag is a breaking change for the e2e suite.
 */
object BookEditTags {
    const val SEARCH_FIELD = "book_edit_search_field"
    const val SEARCH_BUTTON = "book_edit_search_button"
    const val SEARCH_STATUS = "book_edit_search_status"
    const val TITLE_FIELD = "book_edit_title_field"
    const val AUTHOR_FIELD = "book_edit_author_field"
    const val REVIEW_FIELD = "book_edit_review_field"
    const val RATING_SLIDER = "book_edit_rating_slider"
    const val RATING_READOUT = "book_edit_rating_readout"
    const val RATING_CLEAR_BUTTON = "book_edit_rating_clear_button"
    const val CANCEL_BUTTON = "book_edit_cancel_button"
    const val SAVE_BUTTON = "book_edit_save_button"
    const val NOT_FOUND = "book_edit_not_found"
    const val NOT_FOUND_BACK_BUTTON = "book_edit_not_found_back_button"
    const val STATUS_FINISHED = "book_edit_status_finished"
    const val STATUS_WISHLIST = "book_edit_status_wishlist"
    const val STATUS_WARNING = "book_edit_status_warning"
    const val DATE_FIELD = "book_edit_date_field"
    const val DATE_DIALOG = "book_edit_date_dialog"
    const val DATE_CONFIRM_BUTTON = "book_edit_date_confirm_button"

    fun searchResult(index: Int): String = "book_edit_search_result_$index"

    fun error(field: BookEditField): String = "book_edit_error_${field.name.lowercase()}"
}

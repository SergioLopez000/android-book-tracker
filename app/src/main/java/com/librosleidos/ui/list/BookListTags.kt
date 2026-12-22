package com.librosleidos.ui.list

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.ui.components.SearchTags

/**
 * Stable test tags for the book list screen and its delete dialog
 * (`<screen>_<element>[_<id>]`, snake_case). Shared by the screen, the
 * Robolectric tests and, through `e2e/src/pages/tags.ts`, the Appium suite.
 * Renaming a tag is a breaking change for the e2e suite.
 */
object BookListTags {
    const val ADD_BUTTON = "book_list_add_button"
    const val LOADING = "book_list_loading"
    const val EMPTY_STATE = "book_list_empty_state"
    const val LIST = "book_list"
    const val DELETE_DIALOG = "book_list_delete_dialog"
    const val DELETE_CONFIRM_BUTTON = "book_list_delete_confirm_button"
    const val DELETE_CANCEL_BUTTON = "book_list_delete_cancel_button"
    const val FILTER_EMPTY = "book_list_filter_empty"
    const val COUNT = "book_list_count"
    const val SEARCH_BUTTON = "book_list_search_button"
    const val STATS_BUTTON = "book_list_stats_button"
    const val SEARCH_FIELD = "book_list_search_field"
    const val SEARCH_CLOSE_BUTTON = "book_list_search_close_button"
    const val SEARCH_EMPTY = "book_list_search_empty"
    const val TAB_FINISHED = "book_list_tab_finished"
    const val TAB_WISHLIST = "book_list_tab_wishlist"

    /** The top-bar search tags of My books (design D11). */
    val SEARCH = SearchTags(
        button = SEARCH_BUTTON,
        field = SEARCH_FIELD,
        closeButton = SEARCH_CLOSE_BUTTON
    )

    fun filter(filter: DateRangeFilter): String = "book_list_filter_${filter.name.lowercase()}"

    fun minRating(filter: MinRatingFilter): String =
        "book_list_min_rating_${filter.name.lowercase()}"

    fun sort(sort: BookSort): String = "book_list_sort_${sort.name.lowercase()}"

    fun item(id: String): String = "book_list_item_$id"

    fun removeButton(id: String): String = "book_list_remove_button_$id"

    fun ratingBadge(id: String): String = "book_list_rating_badge_$id"

    /** The tab of [status] (want-to-read D13). */
    fun tab(status: EntryStatus): String = "book_list_tab_${status.name.lowercase()}"

    /** The "Mark as read" action of a wishlist row (want-to-read D13). */
    fun markFinishedButton(id: String): String = "book_list_mark_finished_button_$id"
}

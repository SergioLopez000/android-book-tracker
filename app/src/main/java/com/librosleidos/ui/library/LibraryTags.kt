package com.librosleidos.ui.library

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.ui.components.SearchTags

/**
 * The texts that differ between the book and movie libraries (movies-section
 * design D14). [dateGroupLabel] names the date-range row for TalkBack; null
 * adds no label (the book library, unchanged).
 */
data class LibraryCopy(
    val singular: String,
    val plural: String,
    val emptyLibrary: String,
    val filterEmpty: String,
    val searchEmpty: String,
    val dateGroupLabel: String? = null
)

/** The visible labels of the two library tabs (want-to-read D13, S14). */
data class LibraryTabLabels(val finished: String, val wishlist: String)

/**
 * The `<screen>_<element>[_<id>]` tags of a library screen built from its
 * [prefix] (`book_list`, `movie_list`). `LibraryTags("book_list")` builds
 * exactly the `BookListTags` values (design D14, D16).
 */
data class LibraryTags(val prefix: String) {
    val list: String get() = prefix
    val addButton: String get() = "${prefix}_add_button"
    val loading: String get() = "${prefix}_loading"
    val emptyState: String get() = "${prefix}_empty_state"
    val filterEmpty: String get() = "${prefix}_filter_empty"
    val count: String get() = "${prefix}_count"
    val searchEmpty: String get() = "${prefix}_search_empty"
    val deleteDialog: String get() = "${prefix}_delete_dialog"
    val deleteConfirmButton: String get() = "${prefix}_delete_confirm_button"
    val deleteCancelButton: String get() = "${prefix}_delete_cancel_button"

    /** The top-bar search tags of this library. */
    val search: SearchTags
        get() = SearchTags(
            button = "${prefix}_search_button",
            field = "${prefix}_search_field",
            closeButton = "${prefix}_search_close_button"
        )

    fun filter(filter: DateRangeFilter): String = "${prefix}_filter_${filter.name.lowercase()}"

    fun minRating(filter: MinRatingFilter): String =
        "${prefix}_min_rating_${filter.name.lowercase()}"

    fun sort(sort: BookSort): String = "${prefix}_sort_${sort.name.lowercase()}"

    fun item(id: String): String = "${prefix}_item_$id"

    fun removeButton(id: String): String = "${prefix}_remove_button_$id"

    fun ratingBadge(id: String): String = "${prefix}_rating_badge_$id"

    /** The tab of [status] (want-to-read D13: lowercase enum name). */
    fun tab(status: EntryStatus): String = "${prefix}_tab_${status.name.lowercase()}"

    /** The "Mark as read" / "Mark as watched" action of a wishlist row. */
    fun markFinishedButton(id: String): String = "${prefix}_mark_finished_button_$id"
}

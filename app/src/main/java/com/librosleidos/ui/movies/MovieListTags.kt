package com.librosleidos.ui.movies

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.ui.components.SearchTags
import com.librosleidos.ui.library.LibraryTags

/**
 * Stable test tags of the movie library (movies-section design D16, spec
 * movie-library "Movie Library Tags"): the `book_list_*` set with the
 * `movie_list` prefix, built by the shared [LibraryTags]. Mirrored in
 * `e2e/src/pages/tags.ts` (slice 13); renaming one breaks the e2e suite.
 */
object MovieListTags {
    /** The shared builder the screen's library controls use. */
    val LIBRARY = LibraryTags("movie_list")

    const val LIST = "movie_list"
    const val ADD_BUTTON = "movie_list_add_button"
    const val LOADING = "movie_list_loading"
    const val EMPTY_STATE = "movie_list_empty_state"
    const val FILTER_EMPTY = "movie_list_filter_empty"
    const val COUNT = "movie_list_count"
    const val SEARCH_BUTTON = "movie_list_search_button"
    const val STATS_BUTTON = "movie_list_stats_button"
    const val SEARCH_FIELD = "movie_list_search_field"
    const val SEARCH_CLOSE_BUTTON = "movie_list_search_close_button"
    const val SEARCH_EMPTY = "movie_list_search_empty"
    const val DELETE_DIALOG = "movie_list_delete_dialog"
    const val DELETE_CONFIRM_BUTTON = "movie_list_delete_confirm_button"
    const val DELETE_CANCEL_BUTTON = "movie_list_delete_cancel_button"
    const val TAB_FINISHED = "movie_list_tab_finished"
    const val TAB_WISHLIST = "movie_list_tab_wishlist"

    /** The top-bar search tags of My movies. */
    val SEARCH: SearchTags = LIBRARY.search

    fun filter(filter: DateRangeFilter): String = LIBRARY.filter(filter)

    fun minRating(filter: MinRatingFilter): String = LIBRARY.minRating(filter)

    fun sort(sort: BookSort): String = LIBRARY.sort(sort)

    fun item(id: String): String = LIBRARY.item(id)

    fun removeButton(id: String): String = LIBRARY.removeButton(id)

    fun ratingBadge(id: String): String = LIBRARY.ratingBadge(id)

    /** The tab of [status] (want-to-read D13). */
    fun tab(status: EntryStatus): String = LIBRARY.tab(status)

    /** The "Mark as watched" action of a wishlist row (want-to-read D13). */
    fun markFinishedButton(id: String): String = LIBRARY.markFinishedButton(id)

    /** The poster of a row, or its placeholder. */
    fun poster(id: String): String = "movie_list_poster_$id"
}

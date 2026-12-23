package com.librosleidos.ui.movieedit

/**
 * Stable test tags for the movie edit screen (`<screen>_<element>[_<id>]`,
 * snake_case; movie-entry "Movie Entry Accessibility and Tags"). Renaming a
 * tag is a breaking change for the e2e suite.
 */
object MovieEditTags {
    const val TITLE_FIELD = "movie_edit_title_field"
    const val DIRECTOR_FIELD = "movie_edit_director_field"
    const val YEAR_FIELD = "movie_edit_year_field"
    const val DATE_FIELD = "movie_edit_date_field"
    const val DATE_DIALOG = "movie_edit_date_dialog"
    const val DATE_CONFIRM_BUTTON = "movie_edit_date_confirm_button"
    const val RATING_SLIDER = "movie_edit_rating_slider"
    const val RATING_READOUT = "movie_edit_rating_readout"
    const val RATING_CLEAR_BUTTON = "movie_edit_rating_clear_button"
    const val REVIEW_FIELD = "movie_edit_review_field"
    const val CANCEL_BUTTON = "movie_edit_cancel_button"
    const val SAVE_BUTTON = "movie_edit_save_button"
    const val SEARCH_FIELD = "movie_edit_search_field"
    const val SEARCH_BUTTON = "movie_edit_search_button"
    const val SEARCH_STATUS = "movie_edit_search_status"
    const val POSTER = "movie_edit_poster"
    const val POSTER_CLEAR_BUTTON = "movie_edit_poster_clear_button"
    const val NOT_FOUND = "movie_edit_not_found"
    const val NOT_FOUND_BACK_BUTTON = "movie_edit_not_found_back_button"
    const val STATUS_FINISHED = "movie_edit_status_finished"
    const val STATUS_WISHLIST = "movie_edit_status_wishlist"
    const val STATUS_WARNING = "movie_edit_status_warning"

    fun searchResult(index: Int): String = "movie_edit_search_result_$index"

    fun error(field: MovieEditField): String = "movie_edit_error_${field.name.lowercase()}"
}

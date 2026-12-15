package com.librosleidos.ui.stats

/**
 * Stable test tags of a Statistics screen (reading-stats design D8, spec
 * library-statistics "Statistics Tags"), built from the section [prefix].
 * Mirrored in `e2e/src/pages/tags.ts`; renaming one breaks the e2e suite.
 */
class StatsTags(private val prefix: String) {
    val list: String = prefix
    val loading: String = "${prefix}_loading"
    val emptyState: String = "${prefix}_empty_state"
    val backButton: String = "${prefix}_back_button"

    fun row(year: Int): String = "${prefix}_row_$year"

    fun bar(year: Int): String = "${prefix}_bar_$year"

    fun count(year: Int): String = "${prefix}_count_$year"

    companion object {
        val BOOKS = StatsTags("book_stats")
        val MOVIES = StatsTags("movie_stats")
    }
}

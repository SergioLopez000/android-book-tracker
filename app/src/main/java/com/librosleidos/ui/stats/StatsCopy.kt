package com.librosleidos.ui.stats

/**
 * English copy of one section's Statistics screen (reading-stats design D4,
 * D9): the singular and plural noun, the empty message and the title.
 */
data class StatsCopy(
    val singular: String,
    val plural: String,
    val emptyMessage: String,
    val title: String
) {
    companion object {
        val BOOKS = StatsCopy(
            singular = "book",
            plural = "books",
            emptyMessage = "No books to count yet. Add one to see your statistics.",
            title = "Book statistics"
        )
        val MOVIES = StatsCopy(
            singular = "movie",
            plural = "movies",
            emptyMessage = "No movies to count yet. Add one to see your statistics.",
            title = "Movie statistics"
        )
    }
}

/** The TalkBack reading of a row: "2024: 12 books", "2023: 1 book". */
fun statsLabel(copy: StatsCopy, year: Int, count: Int): String =
    "$year: $count ${if (count == 1) copy.singular else copy.plural}"

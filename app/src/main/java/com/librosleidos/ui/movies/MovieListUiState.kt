package com.librosleidos.ui.movies

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie

/**
 * The movie library's state (movies-section design D14), the movie twin of
 * `BookListUiState`: [movies] is what is shown (after the filters and any
 * search), [totalCount] the in-range count before the minimum rating (the
 * count line's "M"), [isSearchActive] true while the query is not blank and
 * [pendingDeleteId] drives the delete confirmation.
 *
 * want-to-read D10: [status] is the selected tab (FINISHED = "Watched",
 * WISHLIST = "Want to watch"); [sort], [minRating] and [dateRange] keep the
 * Watched tab's selections while the wishlist tab is shown.
 */
data class MovieListUiState(
    val movies: List<Movie> = emptyList(),
    val sort: BookSort = BookSort.DATE_FINISHED_DESC,
    val minRating: MinRatingFilter = MinRatingFilter.ALL,
    val totalCount: Int = 0,
    val dateRange: DateRangeFilter = DateRangeFilter.ALL_TIME,
    val isLoading: Boolean = true,
    val isEmpty: Boolean = false,
    val pendingDeleteId: String? = null,
    val isSearchActive: Boolean = false,
    val status: EntryStatus = EntryStatus.FINISHED
)

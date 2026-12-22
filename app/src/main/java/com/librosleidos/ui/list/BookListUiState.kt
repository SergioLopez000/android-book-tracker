package com.librosleidos.ui.list

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter

/**
 * Task 5.1 (design: UI State — `BookListUiState(books, sort, minRating,
 * isLoading, isEmpty)`). State shape only, no logic — TDD-exempt scaffold.
 *
 * [pendingDeleteId] is an addition beyond the design snippet, needed to
 * drive the delete-confirmation dialog (spec: "Delete confirmed",
 * "Delete cancelled") without a separate one-shot channel.
 *
 * [totalCount] is the number of books in the current date range before the
 * minimum-rating filter (the "M" of the count line "N of M books rated 5+",
 * spec: "Filter by Minimum Rating"); `books.size` is the "N".
 *
 * [isSearchActive] is true while the search query is not blank (design D8,
 * spec: "Search the Library"): [books] then holds only the matches and
 * [totalCount] keeps the in-range "M".
 *
 * want-to-read D10: [status] is the selected tab (FINISHED = "Read",
 * WISHLIST = "Want to read"); [sort], [minRating] and [dateRange] keep the
 * Read tab's selections while the wishlist tab is shown.
 */
data class BookListUiState(
    val books: List<Book> = emptyList(),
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

/** The top-bar search of a screen (design D8): open or not, and the typed query. */
data class SearchUiState(val isOpen: Boolean = false, val query: String = "")

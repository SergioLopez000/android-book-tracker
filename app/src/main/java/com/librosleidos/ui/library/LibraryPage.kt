package com.librosleidos.ui.library

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * The sort, filters and tab a library is observed with (defaults: Date, All,
 * All Time, the finished tab). want-to-read D10: [status] is the selected
 * tab; the wishlist tab ignores the other three, which stay kept for the
 * finished tab.
 */
data class LibraryQuery(
    val sort: BookSort = BookSort.DATE_FINISHED_DESC,
    val minRating: MinRatingFilter = MinRatingFilter.ALL,
    val dateRange: DateRangeFilter = DateRangeFilter.ALL_TIME,
    val status: EntryStatus = EntryStatus.FINISHED
)

/**
 * The shown [items] and [totalCount], the number of entries in the date range
 * before the minimum-rating filter (the count line's "M").
 */
data class LibraryPage<T>(val items: List<T>, val totalCount: Int)

/**
 * The library pipeline shared by the book and movie ViewModels (movies-section
 * design D14), extracted from `BookListViewModel`. With a minimum other than
 * [MinRatingFilter.ALL] the date-range-only list is observed too so the page
 * carries the in-range total (rating scale D11); with ALL the total is simply
 * the shown size.
 *
 * want-to-read D10: the status is passed to [source]; the wishlist has no
 * date or rating, so it is observed once with All and All Time.
 */
fun <T> observeLibrary(
    query: LibraryQuery,
    source: (BookSort, MinRatingFilter, DateRangeFilter, EntryStatus) -> Flow<List<T>>
): Flow<LibraryPage<T>> {
    val isWishlist = query.status == EntryStatus.WISHLIST
    val range = if (isWishlist) DateRangeFilter.ALL_TIME else query.dateRange
    val inRange = source(query.sort, MinRatingFilter.ALL, range, query.status)
    if (isWishlist || query.minRating == MinRatingFilter.ALL) {
        return inRange.map { items -> LibraryPage(items, items.size) }
    }
    val shown = source(query.sort, query.minRating, range, query.status)
    return combine(shown, inRange) { items, all -> LibraryPage(items, all.size) }
}

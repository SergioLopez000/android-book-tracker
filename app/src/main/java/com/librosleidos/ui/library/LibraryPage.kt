package com.librosleidos.ui.library

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.MinRatingFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** The sort and filters a library is observed with (defaults: Date, All, All Time). */
data class LibraryQuery(
    val sort: BookSort = BookSort.DATE_FINISHED_DESC,
    val minRating: MinRatingFilter = MinRatingFilter.ALL,
    val dateRange: DateRangeFilter = DateRangeFilter.ALL_TIME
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
 */
fun <T> observeLibrary(
    query: LibraryQuery,
    source: (BookSort, MinRatingFilter, DateRangeFilter) -> Flow<List<T>>
): Flow<LibraryPage<T>> {
    if (query.minRating == MinRatingFilter.ALL) {
        return source(query.sort, MinRatingFilter.ALL, query.dateRange)
            .map { items -> LibraryPage(items, items.size) }
    }
    val inRange = source(query.sort, MinRatingFilter.ALL, query.dateRange)
    val shown = source(query.sort, query.minRating, query.dateRange)
    return combine(shown, inRange) { items, all -> LibraryPage(items, all.size) }
}

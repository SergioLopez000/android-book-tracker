package com.librosleidos.ui.library

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Slice 7 (movies-section design D14): the library pipeline shared by the
 * book and movie ViewModels. The page carries the shown items and the
 * in-range count (the count line's "M"). Spec: movie-library "Filter Movies
 * by Minimum Rating" (foundation). S2.
 */
class ObserveLibraryTest {

    private data class Call(
        val sort: BookSort,
        val min: MinRatingFilter,
        val range: DateRangeFilter,
        val status: EntryStatus = EntryStatus.FINISHED
    )

    private val calls = mutableListOf<Call>()

    private fun source(
        sort: BookSort,
        min: MinRatingFilter,
        range: DateRangeFilter,
        status: EntryStatus
    ): Flow<List<String>> {
        calls += Call(sort, min, range, status)
        return flowOf(if (min == MinRatingFilter.ALL) listOf("a", "b", "c") else listOf("a"))
    }

    @Test
    fun withAll_observesOnce_andTheTotalIsTheShownSize() = runTest {
        val query = LibraryQuery(dateRange = DateRangeFilter.LAST_YEAR)

        val page = observeLibrary(query, ::source).first()

        assertEquals(LibraryPage(items = listOf("a", "b", "c"), totalCount = 3), page)
        assertEquals(
            listOf(
                Call(BookSort.DATE_FINISHED_DESC, MinRatingFilter.ALL, DateRangeFilter.LAST_YEAR)
            ),
            calls
        )
    }

    @Test
    fun withAMinimum_theTotalIsTheInRangeCount() = runTest {
        val query = LibraryQuery(
            sort = BookSort.RATING_DESC,
            minRating = MinRatingFilter.EIGHT_PLUS
        )

        val page = observeLibrary(query, ::source).first()

        assertEquals(LibraryPage(items = listOf("a"), totalCount = 3), page)
        assertEquals(
            setOf(
                Call(BookSort.RATING_DESC, MinRatingFilter.EIGHT_PLUS, DateRangeFilter.ALL_TIME),
                Call(BookSort.RATING_DESC, MinRatingFilter.ALL, DateRangeFilter.ALL_TIME)
            ),
            calls.toSet()
        )
    }

    @Test
    fun defaults_areDateAllAndAllTime() {
        assertEquals(
            LibraryQuery(
                BookSort.DATE_FINISHED_DESC,
                MinRatingFilter.ALL,
                DateRangeFilter.ALL_TIME,
                EntryStatus.FINISHED
            ),
            LibraryQuery()
        )
    }

    /** want-to-read D10: the wishlist ignores sort filters but the query keeps them. */
    @Test
    fun wishlist_observesOnceWithAllAndAllTime_andKeepsTheSelectionsInTheQuery() = runTest {
        val query = LibraryQuery(
            sort = BookSort.RATING_DESC,
            minRating = MinRatingFilter.EIGHT_PLUS,
            dateRange = DateRangeFilter.LAST_YEAR,
            status = EntryStatus.WISHLIST
        )

        val page = observeLibrary(query, ::source).first()

        assertEquals(LibraryPage(items = listOf("a", "b", "c"), totalCount = 3), page)
        assertEquals(
            listOf(
                Call(
                    BookSort.RATING_DESC,
                    MinRatingFilter.ALL,
                    DateRangeFilter.ALL_TIME,
                    EntryStatus.WISHLIST
                )
            ),
            calls
        )
        assertEquals(MinRatingFilter.EIGHT_PLUS, query.minRating)
        assertEquals(DateRangeFilter.LAST_YEAR, query.dateRange)
    }

    @Test
    fun finished_withAMinimum_passesTheFinishedStatusToBothObservations() = runTest {
        val query = LibraryQuery(minRating = MinRatingFilter.FIVE_PLUS)

        observeLibrary(query, ::source).first()

        assertEquals(setOf(EntryStatus.FINISHED), calls.map { it.status }.toSet())
        assertEquals(2, calls.size)
    }
}

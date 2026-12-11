package com.librosleidos.ui.library

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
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
        val range: DateRangeFilter
    )

    private val calls = mutableListOf<Call>()

    private fun source(
        sort: BookSort,
        min: MinRatingFilter,
        range: DateRangeFilter
    ): Flow<List<String>> {
        calls += Call(sort, min, range)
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
                DateRangeFilter.ALL_TIME
            ),
            LibraryQuery()
        )
    }
}

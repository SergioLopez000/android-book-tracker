package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.port.EntryRepository
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/**
 * Task 2.5 (design: delegates sort/minRating to the repository).
 * Spec: "List Read Books", "Sort Book List", "Filter by Minimum Rating".
 * Generic over every [LoggedEntry] (movies-section design D4).
 *
 * Task 4.2 (design D8): resolves [DateRangeFilter] to a nullable epoch-day
 * lower bound via an injected [Clock] (default `systemDefaultZone()`),
 * making bucket boundaries deterministically testable with
 * [Clock.fixed]. `range` defaults to [DateRangeFilter.ALL_TIME] (spec:
 * "histórico" is the default bucket).
 *
 * Design D3 (rating scale): [MinRatingFilter] (default [MinRatingFilter.ALL])
 * resolves to its nullable 1–10 [MinRatingFilter.minimum] for the repository;
 * both filters apply together (AND).
 *
 * want-to-read design D3: [EntryStatus] (default [EntryStatus.FINISHED])
 * selects the tab; the wishlist ignores the sort and both filters and reads
 * oldest added first (design D4, D6).
 */
class GetEntriesUseCase<T : LoggedEntry>(
    private val repository: EntryRepository<T>,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    operator fun invoke(
        sort: BookSort,
        minRating: MinRatingFilter = MinRatingFilter.ALL,
        range: DateRangeFilter = DateRangeFilter.ALL_TIME,
        status: EntryStatus = EntryStatus.FINISHED
    ): Flow<List<T>> {
        val today = LocalDate.now(clock)
        val fromEpochDay = when (range) {
            DateRangeFilter.LAST_MONTH -> today.minusDays(LAST_MONTH_DAYS).toEpochDay()
            DateRangeFilter.LAST_YEAR -> today.minusDays(LAST_YEAR_DAYS).toEpochDay()
            DateRangeFilter.ALL_TIME -> null
        }
        return repository.observe(sort, minRating.minimum, fromEpochDay, status)
    }

    private companion object {
        const val LAST_MONTH_DAYS = 30L
        const val LAST_YEAR_DAYS = 365L
    }
}

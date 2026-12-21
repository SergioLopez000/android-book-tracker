package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.YearCount
import com.librosleidos.domain.model.countByYear
import com.librosleidos.domain.port.EntryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Per-year counts over ALL the entries of one section (reading-stats design
 * D1, D2): no minimum rating, date range or search, so list controls never
 * change the statistics. Books and movies share it, each with its repository.
 *
 * want-to-read design D14 (S8): the repository's default status is finished,
 * so only read books and watched movies are counted; wishlist entries never are.
 */
class GetEntryStatsUseCase<T : LoggedEntry>(private val repository: EntryRepository<T>) {
    operator fun invoke(): Flow<List<YearCount>> =
        repository.observe(BookSort.DATE_FINISHED_DESC, null, null).map(::countByYear)
}

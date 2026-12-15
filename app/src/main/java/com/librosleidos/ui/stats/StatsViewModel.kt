package com.librosleidos.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.YearCount
import com.librosleidos.domain.usecase.GetEntryStatsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Statistics ViewModel shared by Books and Movies (reading-stats design D8):
 * the per-year counts of one section as [StatsUiState], bars relative to the
 * busiest year.
 */
class StatsViewModel<T : LoggedEntry>(getStats: GetEntryStatsUseCase<T>) : ViewModel() {

    val uiState: StateFlow<StatsUiState> = getStats()
        .map { counts -> StatsUiState(isLoading = false, rows = counts.toRows()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatsUiState()
        )
}

private fun List<YearCount>.toRows(): List<StatsRow> {
    val max = maxOfOrNull { it.count } ?: 0
    return map { StatsRow(it.year, it.count, barFraction(it.count, max)) }
}

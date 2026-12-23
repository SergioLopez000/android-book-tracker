package com.librosleidos.ui.stats

/** One year of the Statistics screen; [fraction] is the bar's share of the track. */
data class StatsRow(val year: Int, val count: Int, val fraction: Float)

/** The Statistics screen's state (reading-stats design D8); empty = loaded with no rows. */
data class StatsUiState(val isLoading: Boolean = true, val rows: List<StatsRow> = emptyList()) {
    val isEmpty: Boolean get() = !isLoading && rows.isEmpty()

    companion object {
        /** A bar never shrinks below this share of the track, so every year shows one. */
        const val MIN_BAR_FRACTION = 0.02f
    }
}

/** [count] relative to the busiest year [maxCount], at least [StatsUiState.MIN_BAR_FRACTION]. */
fun barFraction(count: Int, maxCount: Int): Float = if (maxCount <=
    0
) {
    StatsUiState.MIN_BAR_FRACTION
} else {
    (count.toFloat() / maxCount).coerceIn(StatsUiState.MIN_BAR_FRACTION, 1f)
}

package com.librosleidos.ui.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.librosleidos.domain.model.LoggedEntry

/**
 * Reading-stats task 3.3: binds [StatsViewModel] state to the stateless
 * [StatsScreen]. Glue only; registers nothing in the top bar (the title is set
 * by the caller, slice 5). [onBack] serves the "Back" button; system Back is
 * the host's.
 */
@Composable
fun <T : LoggedEntry> StatsRoute(
    viewModel: StatsViewModel<T>,
    copy: StatsCopy,
    tags: StatsTags,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    StatsScreen(state, copy, tags, onBack, modifier)
}

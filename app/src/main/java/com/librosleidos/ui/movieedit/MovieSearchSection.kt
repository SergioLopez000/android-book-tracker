package com.librosleidos.ui.movieedit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.ui.components.MoviePosterImage

/** Title search of the add movie screen, mirroring the book lookup (movie-entry "Movie Metadata Lookup"). */
@Composable
internal fun MovieSearchSection(
    state: MovieEditUiState,
    onQueryChanged: (String) -> Unit,
    onSearchRequested: () -> Unit,
    onResultSelected: (MovieMetadata) -> Unit
) {
    Column {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onQueryChanged,
            modifier = Modifier.fillMaxWidth().testTag(MovieEditTags.SEARCH_FIELD),
            label = { Text("Search by title") },
            singleLine = true
        )
        Button(
            onClick = onSearchRequested,
            modifier = Modifier.testTag(MovieEditTags.SEARCH_BUTTON)
        ) { Text("Search") }
        SearchStatus(state.search, onResultSelected)
    }
}

@Composable
private fun SearchStatus(search: MovieSearchState, onResultSelected: (MovieMetadata) -> Unit) {
    when (search) {
        is MovieSearchState.Results -> if (search.results.isEmpty()) {
            StatusText("No matches. You can still enter the details manually.")
        } else {
            Column {
                search.results.forEachIndexed { index, result ->
                    ResultRow(index, result, onResultSelected)
                }
            }
        }

        MovieSearchState.Loading -> StatusText("Searching…")

        MovieSearchState.Unavailable ->
            StatusText("Search unavailable. You can still enter the details manually.")

        MovieSearchState.Idle -> Unit
    }
}

@Composable
private fun StatusText(text: String) {
    Text(text, modifier = Modifier.testTag(MovieEditTags.SEARCH_STATUS))
}

/** One result: a decorative poster preview plus "title (year)", announced as that text. */
@Composable
private fun ResultRow(index: Int, result: MovieMetadata, onChosen: (MovieMetadata) -> Unit) {
    TextButton(
        onClick = { onChosen(result) },
        modifier = Modifier.fillMaxWidth().testTag(MovieEditTags.searchResult(index))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            MoviePosterImage(
                posterUrl = result.posterUrl,
                contentDescription = null,
                modifier = Modifier.size(ThumbWidth, ThumbHeight)
            )
            Text(
                text = result.year?.let { "${result.title} ($it)" } ?: result.title,
                modifier = Modifier.weight(1f).padding(start = 12.dp)
            )
        }
    }
}

private val ThumbWidth = 40.dp
private val ThumbHeight = 60.dp

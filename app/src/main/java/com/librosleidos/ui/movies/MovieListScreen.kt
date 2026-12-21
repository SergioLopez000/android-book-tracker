package com.librosleidos.ui.movies

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.ui.components.MoviePosterImage
import com.librosleidos.ui.components.RatingBadge
import com.librosleidos.ui.e2eRoot
import com.librosleidos.ui.library.CountLine
import com.librosleidos.ui.library.DateRangeRow
import com.librosleidos.ui.library.LibraryCopy
import com.librosleidos.ui.library.MinRatingChips
import com.librosleidos.ui.library.SortChips
import com.librosleidos.ui.library.libraryBody

/**
 * The stateless movie library (movies-section design D14): the shared
 * `ui/library` controls with the movie copy and the `movie_list` tags, an
 * "Add movie" text button (proposal Q2), the movie rows and the delete
 * confirmation. [MovieListRoute] binds [MovieListViewModel] to it. Spec:
 * movie-library "List Movies", "Filter Movies by Minimum Rating", "Search
 * Movies", "Delete Movie Entry", "Movie Library Tags".
 */
@Composable
fun MovieListScreen(
    state: MovieListUiState,
    onSortSelected: (BookSort) -> Unit,
    onMinRatingSelected: (MinRatingFilter) -> Unit,
    onDeleteRequested: (String) -> Unit,
    onDeleteConfirmed: () -> Unit,
    onDeleteCancelled: () -> Unit,
    modifier: Modifier = Modifier,
    onDateRangeSelected: (DateRangeFilter) -> Unit = {},
    onAddRequested: () -> Unit = {},
    onMovieClicked: (String) -> Unit = {}
) {
    val tags = MovieListTags.LIBRARY
    LazyColumn(modifier = modifier.fillMaxSize().testTag(MovieListTags.LIST)) {
        item(key = "library_header") {
            Column {
                TextButton(
                    onClick = onAddRequested,
                    modifier = Modifier.testTag(MovieListTags.ADD_BUTTON)
                ) { Text("Add movie") }

                DateRangeRow(
                    selected = state.dateRange,
                    onSelected = onDateRangeSelected,
                    copy = MovieLibraryCopy,
                    tags = tags
                )
                SortChips(selected = state.sort, onSelected = onSortSelected, tags = tags)
                MinRatingChips(
                    selected = state.minRating,
                    onSelected = onMinRatingSelected,
                    tags = tags
                )

                if (!state.isLoading) {
                    CountLine(
                        shown = state.movies.size,
                        total = state.totalCount,
                        minRating = state.minRating,
                        isSearchActive = state.isSearchActive,
                        copy = MovieLibraryCopy,
                        tags = tags
                    )
                }
            }
        }

        libraryBody(
            isLoading = state.isLoading,
            isEmpty = state.isEmpty,
            isSearchActive = state.isSearchActive,
            minRating = state.minRating,
            copy = MovieLibraryCopy,
            tags = tags
        ) {
            items(items = state.movies, key = { it.id }) { movie ->
                MovieListItem(
                    movie = movie,
                    onRemoveRequested = onDeleteRequested,
                    onClicked = onMovieClicked
                )
            }
        }
    }

    val pendingId = state.pendingDeleteId
    if (pendingId != null) {
        DeleteMovieDialog(
            title = state.movies.find { it.id == pendingId }?.title.orEmpty(),
            onConfirm = onDeleteConfirmed,
            onCancel = onDeleteCancelled
        )
    }
}

/** The movie library's texts (design D14). */
private val MovieLibraryCopy = LibraryCopy(
    singular = "movie",
    plural = "movies",
    emptyLibrary = "No movies yet. Add one to get started.",
    filterEmpty = "No movies match this minimum rating. Choose All to see all your movies.",
    searchEmpty = "No movies match your search.",
    dateGroupLabel = "Date watched"
)

/** "director · year" with only the present parts; null when both are empty. */
private fun Movie.creditLine(): String? = listOfNotNull(director.ifBlank { null }, year?.toString())
    .joinToString(" · ")
    .ifEmpty { null }

@Composable
private fun MovieListItem(
    movie: Movie,
    onRemoveRequested: (String) -> Unit,
    onClicked: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(MovieListTags.item(movie.id))
            .clickable { onClicked(movie.id) }
            .padding(16.dp)
    ) {
        // Decorative: the row text announces the movie. Fixed size, no layout shift.
        MoviePosterImage(
            posterUrl = movie.posterUrl,
            contentDescription = null,
            modifier = Modifier.size(PosterWidth, PosterHeight)
                .testTag(MovieListTags.poster(movie.id))
        )
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            MovieDetails(movie, onRemoveRequested)
        }
    }
}

private val PosterWidth = 56.dp
private val PosterHeight = 84.dp

@Composable
private fun MovieDetails(movie: Movie, onRemoveRequested: (String) -> Unit) {
    Column {
        Text(text = movie.title)
        movie.creditLine()?.let { Text(text = it) }
        movie.dateWatched?.let { Text(text = "Watched $it") }
        RatingBadge(
            rating = movie.rating?.value,
            modifier = Modifier.testTag(MovieListTags.ratingBadge(movie.id))
        )
        if (movie.review.isNotBlank()) {
            Text(text = movie.review)
        }
        TextButton(
            onClick = { onRemoveRequested(movie.id) },
            modifier = Modifier.testTag(MovieListTags.removeButton(movie.id))
        ) { Text("Remove") }
    }
}

@Composable
private fun DeleteMovieDialog(title: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        modifier = Modifier.e2eRoot().testTag(MovieListTags.DELETE_DIALOG),
        title = { Text("Delete movie?") },
        text = { Text("Remove \"$title\" from your movies? This cannot be undone.") },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag(MovieListTags.DELETE_CONFIRM_BUTTON)
            ) { Text("Delete") }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag(MovieListTags.DELETE_CANCEL_BUTTON)
            ) { Text("Cancel") }
        }
    )
}

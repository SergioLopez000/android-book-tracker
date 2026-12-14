package com.librosleidos.ui.lists

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.librosleidos.domain.model.Movie
import com.librosleidos.ui.components.RatingBadge

/** The movie list detail copy (movies-section design D15): "Add movie", "Copy from my movies", `list_detail_movie_*`. */
val MovieListDetailCopy = ListDetailCopy<Movie>(
    addLabel = "Add movie",
    addTag = ListsTags.ADD_MOVIE_BUTTON,
    copyLabel = "Copy from my movies",
    copyDialogTitle = "Copy a movie into this list",
    nothingToCopy = "You have no movies to copy.",
    searchEmpty = "No movies match your search.",
    entryTag = ListsTags::movie,
    copyLine = { movie -> listOfNotNull(movie.title, movie.creditLine()).joinToString(" - ") }
)

/** "director · year" with only the present parts; null when both are empty. */
internal fun Movie.creditLine(): String? =
    listOfNotNull(director.ifBlank { null }, year?.toString())
        .joinToString(" · ")
        .ifEmpty { null }

/** The movie list detail: [ListDetailScreen] with the movie copy and row (title, credit line, badge). */
@Composable
fun MovieListDetailScreen(
    state: ListDetailUiState<Movie>,
    onAddMovie: () -> Unit,
    onMovieClicked: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onCopyRequested: () -> Unit,
    onCopyDismissed: () -> Unit,
    onCopyMovie: (String) -> Unit,
    modifier: Modifier = Modifier,
    onInviteRequested: () -> Unit = {}
) {
    ListDetailScreen(
        state = state,
        copy = MovieListDetailCopy,
        row = { movie ->
            Text(text = movie.title)
            movie.creditLine()?.let { Text(text = it) }
            RatingBadge(
                rating = movie.rating?.value,
                modifier = Modifier.testTag(ListsTags.movieRating(movie.id))
            )
        },
        onAdd = onAddMovie,
        onEntryClicked = onMovieClicked,
        onRemoveMember = onRemoveMember,
        onCopyRequested = onCopyRequested,
        onCopyDismissed = onCopyDismissed,
        onCopyEntry = onCopyMovie,
        modifier = modifier,
        onInviteRequested = onInviteRequested
    )
}

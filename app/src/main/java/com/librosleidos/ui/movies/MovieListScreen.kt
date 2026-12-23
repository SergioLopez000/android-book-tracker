package com.librosleidos.ui.movies

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.ui.components.MoviePosterImage
import com.librosleidos.ui.components.RatingBadge
import com.librosleidos.ui.e2eRoot
import com.librosleidos.ui.library.CountLine
import com.librosleidos.ui.library.DateRangeRow
import com.librosleidos.ui.library.LibraryCopy
import com.librosleidos.ui.library.LibraryTabLabels
import com.librosleidos.ui.library.LibraryTabs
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
 *
 * want-to-read D10, D13: "Watched" / "Want to watch" tabs are fixed above the
 * list and report [onTabSelected]; the Watched tab keeps its rows and
 * controls. The Want to watch tab keeps "Add movie" and the count line, hides
 * the date-range, sort and minimum-rating controls (their selections stay in
 * [state] for Watched), and its rows show poster, title, "director · year",
 * "Mark as watched" ([onMarkFinished]) and "Remove", with no badge, date or
 * review. "Add movie" shares the count line's row, so a 320x640 screen still
 * shows the first row's title below the tabs (as the books, PR #246).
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
    onMovieClicked: (String) -> Unit = {},
    onTabSelected: (EntryStatus) -> Unit = {},
    onMarkFinished: (String) -> Unit = {}
) {
    val tags = MovieListTags.LIBRARY
    val isWishlist = state.status == EntryStatus.WISHLIST
    // The wishlist has no rating: the Watched tab's minimum must not pick its messages.
    val minRating = if (isWishlist) MinRatingFilter.ALL else state.minRating
    val copy = if (isWishlist) WishlistLibraryCopy else MovieLibraryCopy
    Column(modifier = modifier.fillMaxSize()) {
        LibraryTabs(
            selected = state.status,
            onSelected = onTabSelected,
            labels = MovieTabLabels,
            tags = tags
        )
        LazyColumn(modifier = Modifier.weight(1f).testTag(MovieListTags.LIST)) {
            item(key = "library_header") {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (!state.isLoading) {
                                CountLine(
                                    shown = state.movies.size,
                                    total = state.totalCount,
                                    minRating = minRating,
                                    isSearchActive = state.isSearchActive,
                                    copy = copy,
                                    tags = tags
                                )
                            }
                        }
                        TextButton(
                            onClick = onAddRequested,
                            modifier = Modifier.testTag(MovieListTags.ADD_BUTTON)
                        ) { Text("Add movie") }
                    }

                    if (!isWishlist) {
                        WatchedControls(
                            state = state,
                            onDateRangeSelected = onDateRangeSelected,
                            onSortSelected = onSortSelected,
                            onMinRatingSelected = onMinRatingSelected
                        )
                    }
                }
            }

            libraryBody(
                isLoading = state.isLoading,
                isEmpty = state.isEmpty,
                isSearchActive = state.isSearchActive,
                minRating = minRating,
                copy = copy,
                tags = tags
            ) {
                items(items = state.movies, key = { it.id }) { movie ->
                    if (isWishlist) {
                        WishlistMovieItem(
                            movie = movie,
                            onMarkFinished = onMarkFinished,
                            onRemoveRequested = onDeleteRequested,
                            onClicked = onMovieClicked
                        )
                    } else {
                        MovieListItem(
                            movie = movie,
                            onRemoveRequested = onDeleteRequested,
                            onClicked = onMovieClicked
                        )
                    }
                }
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

/** The Want to watch tab's texts: only the empty message differs (want-to-read D13). */
private val WishlistLibraryCopy = MovieLibraryCopy.copy(
    emptyLibrary = "Nothing in Want to watch yet. Add a movie you plan to watch."
)

/** The movie tab labels confirmed by the user (S14). */
private val MovieTabLabels = LibraryTabLabels(finished = "Watched", wishlist = "Want to watch")

/** The Watched tab's date-range, sort and minimum-rating controls, unchanged. */
@Composable
private fun WatchedControls(
    state: MovieListUiState,
    onDateRangeSelected: (DateRangeFilter) -> Unit,
    onSortSelected: (BookSort) -> Unit,
    onMinRatingSelected: (MinRatingFilter) -> Unit
) {
    val tags = MovieListTags.LIBRARY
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
}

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
    MovieRow(movie = movie, onClicked = onClicked) {
        MovieDetails(movie, onRemoveRequested)
    }
}

/**
 * A Want to watch row (want-to-read D13): poster, title, "director · year",
 * "Mark as watched" and "Remove"; no rating badge, date or review (the date
 * added only orders).
 */
@Composable
private fun WishlistMovieItem(
    movie: Movie,
    onMarkFinished: (String) -> Unit,
    onRemoveRequested: (String) -> Unit,
    onClicked: (String) -> Unit
) {
    MovieRow(movie = movie, onClicked = onClicked) {
        Text(text = movie.title)
        movie.creditLine()?.let { Text(text = it) }
        Row {
            TextButton(
                onClick = { onMarkFinished(movie.id) },
                modifier = Modifier.testTag(MovieListTags.markFinishedButton(movie.id))
            ) { Text("Mark as watched") }
            TextButton(
                onClick = { onRemoveRequested(movie.id) },
                modifier = Modifier.testTag(MovieListTags.removeButton(movie.id))
            ) { Text("Remove") }
        }
    }
}

/** A movie row: the poster beside the texts; the whole row is the tagged click target. */
@Composable
private fun MovieRow(
    movie: Movie,
    onClicked: (String) -> Unit,
    content: @Composable ColumnScope.() -> Unit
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
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp), content = content)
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

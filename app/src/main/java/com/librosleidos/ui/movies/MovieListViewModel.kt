package com.librosleidos.ui.movies

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.searchEntries
import com.librosleidos.domain.usecase.DeleteEntryUseCase
import com.librosleidos.domain.usecase.GetEntriesUseCase
import com.librosleidos.ui.library.LibraryQuery
import com.librosleidos.ui.library.observeLibrary
import com.librosleidos.ui.list.SearchUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Keeps only the movies matching a non-blank [query]; `totalCount` (the "M") is untouched. */
private fun MovieListUiState.withSearch(query: String): MovieListUiState {
    if (query.isBlank()) return this
    val matches = searchEntries(movies, query)
    return copy(movies = matches, isEmpty = matches.isEmpty(), isSearchActive = true)
}

/**
 * The movie library (movies-section design D14), the movie twin of
 * `BookListViewModel`: the shared `observeLibrary` pipeline over
 * [getMovies], the search applied after the repository's filter and sort
 * (title or director, so typing never re-queries), and the delete
 * confirmation. Spec: movie-library "Sort Movies", "Filter Movies by Date
 * Range", "Filter Movies by Minimum Rating", "Search Movies", "Delete Movie
 * Entry".
 *
 * want-to-read D10: the selected tab is [LibraryQuery.status] (default
 * FINISHED, so a new ViewModel starts on "Watched"); the search applies to
 * the page of the selected tab and is kept across a tab switch (S9).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MovieListViewModel(
    private val getMovies: GetEntriesUseCase<Movie>,
    private val deleteMovie: DeleteEntryUseCase<Movie>
) : ViewModel() {

    private val query = MutableStateFlow(LibraryQuery())
    private val pendingDeleteId = MutableStateFlow<String?>(null)
    private val search = MutableStateFlow(SearchUiState())

    val searchState: StateFlow<SearchUiState> = search.asStateFlow()

    val uiState: StateFlow<MovieListUiState> = query
        .flatMapLatest { current -> observeList(getMovies, current) }
        .combine(search) { state, current -> state.withSearch(current.query) }
        .combine(pendingDeleteId) { state, pendingId -> state.copy(pendingDeleteId = pendingId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MovieListUiState(isLoading = true)
        )

    fun onSortSelected(sort: BookSort) {
        query.value = query.value.copy(sort = sort)
    }

    fun onMinRatingSelected(minRating: MinRatingFilter) {
        query.value = query.value.copy(minRating = minRating)
    }

    fun onDateRangeSelected(dateRange: DateRangeFilter) {
        query.value = query.value.copy(dateRange = dateRange)
    }

    fun onTabSelected(status: EntryStatus) {
        query.value = query.value.copy(status = status)
    }

    fun onSearchOpened() {
        search.value = search.value.copy(isOpen = true)
    }

    fun onSearchQueryChanged(query: String) {
        search.value = search.value.copy(query = query)
    }

    /** Close action, system Back and opening a movie: closed and cleared. */
    fun onSearchClosed() {
        search.value = SearchUiState()
    }

    fun onDeleteRequested(id: String) {
        pendingDeleteId.value = id
    }

    fun onDeleteCancelled() {
        pendingDeleteId.value = null
    }

    fun onDeleteConfirmed() {
        val id = pendingDeleteId.value ?: return
        pendingDeleteId.value = null
        viewModelScope.launch {
            deleteMovie(id)
        }
    }
}

/** The [MovieListUiState] of [current] read through the shared library pipeline. */
private fun observeList(
    getMovies: GetEntriesUseCase<Movie>,
    current: LibraryQuery
): Flow<MovieListUiState> {
    val pages = observeLibrary(current) { sort, minRating, range, status ->
        getMovies(sort, minRating, range, status)
    }
    return pages.map { page ->
        MovieListUiState(
            movies = page.items,
            sort = current.sort,
            minRating = current.minRating,
            totalCount = page.totalCount,
            dateRange = current.dateRange,
            isLoading = false,
            isEmpty = page.items.isEmpty(),
            status = current.status
        )
    }
}

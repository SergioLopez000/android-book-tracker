package com.librosleidos.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.searchBooks
import com.librosleidos.domain.usecase.DeleteBookUseCase
import com.librosleidos.domain.usecase.GetBooksUseCase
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

private data class ListQuery(
    val sort: BookSort,
    val minRating: MinRatingFilter,
    val dateRange: DateRangeFilter
)

/** Keeps only the books matching a non-blank [query]; `totalCount` (the "M") is untouched (D8). */
private fun BookListUiState.withSearch(query: String): BookListUiState {
    if (query.isBlank()) return this
    val matches = searchBooks(books, query)
    return copy(books = matches, isEmpty = matches.isEmpty(), isSearchActive = true)
}

/**
 * Task 5.2 (design: Data Flow — `BookListRoute ← StateFlow ←
 * BookListViewModel ← GetBooksUseCase`). Spec: "List Read Books",
 * "Sort Book List", "Filter by Minimum Rating", "Delete confirmed",
 * "Delete cancelled".
 *
 * Query changes flow through `MutableStateFlow<ListQuery> → flatMapLatest →
 * stateIn(WhileSubscribed(5_000))` exactly as design's Data Flow section
 * describes; [pendingDeleteId] is combined in separately since it does not
 * affect the underlying repository query.
 *
 * Rating scale D11: with a minimum other than [MinRatingFilter.ALL] the
 * date-range-only list is observed too, so [BookListUiState.totalCount]
 * carries the count line's "M" (with ALL it is simply the shown size).
 *
 * List search (design D3, D8): [searchState] is a plain `MutableStateFlow`
 * the top-bar field reads directly; its query is applied with `searchBooks`
 * after the repository's filter and sort, so typing never re-queries.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BookListViewModel(
    private val getBooks: GetBooksUseCase,
    private val deleteBook: DeleteBookUseCase
) : ViewModel() {

    private val query = MutableStateFlow(
        ListQuery(
            sort = BookSort.DATE_FINISHED_DESC,
            minRating = MinRatingFilter.ALL,
            dateRange = DateRangeFilter.ALL_TIME
        )
    )
    private val pendingDeleteId = MutableStateFlow<String?>(null)
    private val search = MutableStateFlow(SearchUiState())

    val searchState: StateFlow<SearchUiState> = search.asStateFlow()

    val uiState: StateFlow<BookListUiState> = query
        .flatMapLatest(::observeList)
        .combine(search) { state, current -> state.withSearch(current.query) }
        .combine(pendingDeleteId) { state, pendingId -> state.copy(pendingDeleteId = pendingId) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = BookListUiState(isLoading = true)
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

    fun onSearchOpened() {
        search.value = search.value.copy(isOpen = true)
    }

    fun onSearchQueryChanged(query: String) {
        search.value = search.value.copy(query = query)
    }

    /** Close action, system Back and opening a book: closed and cleared (D6, D8). */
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
            deleteBook(id)
        }
    }

    private fun observeList(current: ListQuery): Flow<BookListUiState> {
        fun state(books: List<Book>, totalCount: Int) = BookListUiState(
            books = books,
            sort = current.sort,
            minRating = current.minRating,
            totalCount = totalCount,
            dateRange = current.dateRange,
            isLoading = false,
            isEmpty = books.isEmpty()
        )
        if (current.minRating == MinRatingFilter.ALL) {
            return getBooks(current.sort, MinRatingFilter.ALL, current.dateRange)
                .map { books -> state(books, books.size) }
        }
        val inRange = getBooks(current.sort, MinRatingFilter.ALL, current.dateRange)
        val shown = getBooks(current.sort, current.minRating, current.dateRange)
        return combine(shown, inRange) { books, all -> state(books, all.size) }
    }
}

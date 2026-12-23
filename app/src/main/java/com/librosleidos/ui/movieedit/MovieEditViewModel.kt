package com.librosleidos.ui.movieedit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MetadataQueryBounds
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.domain.model.isAllowedPosterUrl
import com.librosleidos.domain.usecase.GetEntryByIdUseCase
import com.librosleidos.domain.usecase.SaveMovieOutcome
import com.librosleidos.domain.usecase.SaveMovieRejection
import com.librosleidos.domain.usecase.SaveMovieRequest
import com.librosleidos.domain.usecase.SaveMovieUseCase
import com.librosleidos.domain.usecase.SearchMovieMetadataUseCase
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One-shot events of the movie form; [SaveCompleted] fires navigation exactly once. */
sealed interface MovieEditEffect {
    data object SaveCompleted : MovieEditEffect
}

/**
 * Movie form logic (movies-section design D13), mirroring
 * [com.librosleidos.ui.edit.BookEditViewModel], with the title lookup on the add screen.
 * Spec: movie-entry "Add Movie Manually", "Validate Movie Fields", "Edit
 * Existing Movie". [clock] gives today (the default date watched) and the
 * current year written in the year message; pass the same clock as
 * [saveMovie]'s.
 *
 * want-to-read design D12 (spec movie-entry "Movie Status", "Mark a Movie as
 * Watched", "Move a Movie Back to Want to Watch"): [statusEditable] shows the
 * status control; a new movie starts with [initialStatus], watched with today
 * from [clock] or want to watch without a date. A loaded want-to-watch movie
 * opens without a date unless [markFinished], which opens it as watched with
 * today, no rating and an empty comment.
 */
@Suppress("TooManyFunctions", "LongParameterList")
class MovieEditViewModel(
    private val saveMovie: SaveMovieUseCase,
    private val getMovieById: GetEntryByIdUseCase<Movie>,
    private val clock: Clock = Clock.systemDefaultZone(),
    movieId: String? = null,
    private val searchMetadata: SearchMovieMetadataUseCase? = null,
    statusEditable: Boolean = false,
    initialStatus: EntryStatus = EntryStatus.FINISHED,
    private val markFinished: Boolean = false
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MovieEditUiState(
            id = movieId,
            dateWatched = LocalDate.now(clock).takeIf { initialStatus == EntryStatus.FINISHED },
            searchEnabled = movieId == null && searchMetadata != null,
            status = initialStatus,
            statusEditable = statusEditable
        )
    )
    private var searchJob: Job? = null
    val uiState: StateFlow<MovieEditUiState> = _uiState.asStateFlow()

    private val _effects = Channel<MovieEditEffect>(Channel.BUFFERED)
    val effects: Flow<MovieEditEffect> = _effects.receiveAsFlow()

    init {
        if (movieId != null) {
            viewModelScope.launch { load(movieId) }
        }
    }

    private suspend fun load(movieId: String) {
        val movie = getMovieById(movieId)
        if (movie == null) {
            _uiState.update { it.copy(notFound = true) }
            return
        }
        _uiState.update { loaded(it, movie) }
    }

    private fun loaded(state: MovieEditUiState, movie: Movie): MovieEditUiState {
        val form = state.copy(
            id = movie.id,
            title = movie.title,
            director = movie.director,
            year = movie.year?.toString().orEmpty(),
            rating = movie.rating?.value,
            review = movie.review,
            posterUrl = movie.posterUrl?.takeIf(::isAllowedPosterUrl),
            dateWatched = movie.dateWatched,
            status = movie.status,
            loadedStatus = movie.status,
            addedAt = movie.addedAt
        )
        return if (markFinished) asWatched(form) else form
    }

    /** "Watched" keeps a draft date; a want-to-watch movie has none, so it gets today (D12). */
    private fun asWatched(state: MovieEditUiState): MovieEditUiState = state.copy(
        status = EntryStatus.FINISHED,
        dateWatched = state.dateWatched ?: LocalDate.now(clock)
    )

    fun onStatusChanged(status: EntryStatus) {
        _uiState.update {
            when (status) {
                EntryStatus.FINISHED -> asWatched(it)
                EntryStatus.WISHLIST -> it.copy(status = EntryStatus.WISHLIST)
            }
        }
    }

    fun onTitleChanged(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    fun onDirectorChanged(director: String) {
        _uiState.update { it.copy(director = director) }
    }

    /** Keeps only the digits; input longer than [YEAR_DIGITS] digits is ignored. */
    fun onYearChanged(year: String) {
        val digits = year.filter(Char::isDigit)
        if (digits.length > YEAR_DIGITS) return
        _uiState.update { it.copy(year = digits) }
    }

    fun onRatingChanged(rating: Int?) {
        _uiState.update { it.copy(rating = rating) }
    }

    fun onReviewChanged(review: String) {
        _uiState.update { it.copy(review = review) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    /** Queries outside 2..200 characters after trim never reach the use case; a newer search wins. */
    fun onSearchRequested() {
        val lookup = searchMetadata ?: return
        val query = _uiState.value.searchQuery.trim()
        if (query.length !in MetadataQueryBounds.RANGE) return
        searchJob?.cancel()
        _uiState.update { it.copy(search = MovieSearchState.Loading) }
        searchJob = viewModelScope.launch {
            val outcome = lookup(query)
            _uiState.update {
                it.copy(
                    search = if (outcome.unavailable) {
                        MovieSearchState.Unavailable
                    } else {
                        MovieSearchState.Results(outcome.items)
                    }
                )
            }
        }
    }

    /** Prefills only what the result has; never the director, never a non-allowlisted poster. */
    fun onResultSelected(result: MovieMetadata) {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                title = result.title,
                year = result.year?.toString() ?: it.year,
                posterUrl = result.posterUrl?.takeIf(::isAllowedPosterUrl) ?: it.posterUrl,
                search = MovieSearchState.Idle
            )
        }
    }

    fun onPosterCleared() {
        _uiState.update { it.copy(posterUrl = null) }
    }

    fun onDateWatchedChanged(dateWatched: LocalDate) {
        _uiState.update { it.copy(dateWatched = dateWatched) }
    }

    fun onSaveRequested() {
        val current = _uiState.value
        if (current.notFound) return
        _uiState.update { it.copy(isSaving = true, fieldErrors = emptyMap()) }
        viewModelScope.launch {
            val outcome = saveMovie(current.toRequest())
            when (outcome) {
                is SaveMovieOutcome.Saved -> {
                    _uiState.update { it.copy(id = outcome.id, isSaving = false) }
                    _effects.send(MovieEditEffect.SaveCompleted)
                }

                is SaveMovieOutcome.Rejected -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        fieldErrors = mapOf(
                            movieEditFieldError(outcome.reason, LocalDate.now(clock).year)
                        )
                    )
                }
            }
        }
    }

    private companion object {
        const val YEAR_DIGITS = 4
    }
}

/**
 * The form as a save request; an empty year means no year. A want-to-watch movie drops the draft
 * date, rating and comment and sends the date added it loaded (null for a new one or a watched
 * movie moved back, so the server stamps it); a watched movie never sends a date added (D12).
 */
private fun MovieEditUiState.toRequest(): SaveMovieRequest {
    val wishlist = status == EntryStatus.WISHLIST
    return SaveMovieRequest(
        id = id,
        title = title,
        director = director,
        year = year.toIntOrNull(),
        rating = if (wishlist) null else rating,
        review = if (wishlist) "" else review,
        dateWatched = if (wishlist) null else dateWatched,
        posterUrl = posterUrl,
        status = status,
        addedAt = if (wishlist) addedAt else null
    )
}

/** The form field and message of a save rejection (want-to-read design D13). */
internal fun movieEditFieldError(
    reason: SaveMovieRejection,
    currentYear: Int
): Pair<MovieEditField, String> = when (reason) {
    SaveMovieRejection.BLANK_TITLE -> MovieEditField.TITLE to "Title is required."

    SaveMovieRejection.INVALID_YEAR -> MovieEditField.YEAR to yearMessage(currentYear)

    SaveMovieRejection.INVALID_RATING ->
        MovieEditField.RATING to "Rating must be a whole number from 1 to 10."

    SaveMovieRejection.FUTURE_DATE_WATCHED ->
        MovieEditField.DATE_WATCHED to "Date watched cannot be in the future."

    SaveMovieRejection.MISSING_DATE_WATCHED ->
        MovieEditField.DATE_WATCHED to "Date watched is required."

    SaveMovieRejection.WISHLIST_HAS_FINISHED_FIELDS ->
        MovieEditField.STATUS to "Want to watch items cannot have a date, rating or comment."

    SaveMovieRejection.WISHLIST_NOT_ALLOWED ->
        MovieEditField.STATUS to "Lists only hold watched movies."
}

private fun yearMessage(currentYear: Int): String =
    "Year must be a whole number from ${SaveMovieUseCase.MIN_YEAR} to $currentYear."

package com.librosleidos.ui.movieedit

import app.cash.turbine.test
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.usecase.FakeMovieRepository
import com.librosleidos.domain.usecase.GetEntryByIdUseCase
import com.librosleidos.domain.usecase.SaveMovieRejection
import com.librosleidos.domain.usecase.SaveMovieUseCase
import com.librosleidos.ui.MainDispatcherRule
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Movies-section task 5.1 (design D13). Spec: movie-entry "Add Movie
 * Manually", "Validate Movie Fields", "Edit Existing Movie", "Movie Entry
 * Accessibility and Tags". The clock is fixed at 2026-06-15.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MovieEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 6, 15)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)

    private val storedMovie = Movie(
        id = "m7",
        title = "Arrival",
        director = "Denis Villeneuve",
        year = 2016,
        rating = Rating(7),
        review = "Linguistics.",
        dateWatched = LocalDate.of(2025, 2, 22)
    )

    private fun viewModel(
        repository: FakeMovieRepository = FakeMovieRepository(),
        movieId: String? = null
    ) = MovieEditViewModel(
        saveMovie = SaveMovieUseCase(repository, clock = clock),
        getMovieById = GetEntryByIdUseCase(repository),
        clock = clock,
        movieId = movieId
    )

    @Test
    fun `add mode starts with empty fields, no rating and today`() {
        val state = viewModel().uiState.value

        assertNull(state.id)
        assertEquals("", state.title)
        assertEquals("", state.director)
        assertEquals("", state.year)
        assertNull(state.rating)
        assertEquals("", state.review)
        assertEquals(today, state.dateWatched)
        assertTrue(state.fieldErrors.isEmpty())
        assertFalse(state.notFound)
    }

    @Test
    fun `year keeps only digits and at most four`() {
        val vm = viewModel()

        vm.onYearChanged("20a2")
        assertEquals("202", vm.uiState.value.year)
        vm.onYearChanged("2023")
        assertEquals("2023", vm.uiState.value.year)
        vm.onYearChanged("20234")
        assertEquals("2023", vm.uiState.value.year)
    }

    @Test
    fun `field changes update the state`() {
        val vm = viewModel()

        vm.onTitleChanged("Past Lives")
        vm.onDirectorChanged("Celine Song")
        vm.onRatingChanged(8)
        vm.onReviewChanged("Tender.")
        vm.onDateWatchedChanged(LocalDate.of(2025, 2, 22))

        val state = vm.uiState.value
        assertEquals("Past Lives", state.title)
        assertEquals("Celine Song", state.director)
        assertEquals(8, state.rating)
        assertEquals("Tender.", state.review)
        assertEquals(LocalDate.of(2025, 2, 22), state.dateWatched)
    }

    @Test
    fun `blank title shows the title error and saves nothing`() = runTest {
        val repository = FakeMovieRepository()
        val vm = viewModel(repository)

        vm.effects.test {
            vm.onTitleChanged("   ")
            vm.onSaveRequested()
            expectNoEvents()
        }

        assertEquals(
            mapOf(MovieEditField.TITLE to "Title is required."),
            vm.uiState.value.fieldErrors
        )
        assertEquals(0, repository.saveCount)
        assertFalse(vm.uiState.value.isSaving)
    }

    @Test
    fun `year 1887 shows the year error with the current year`() = runTest {
        val repository = FakeMovieRepository()
        val vm = viewModel(repository)

        vm.onTitleChanged("Roundhay")
        vm.onYearChanged("1887")
        vm.onSaveRequested()

        assertEquals(
            mapOf(MovieEditField.YEAR to "Year must be a whole number from 1888 to 2026."),
            vm.uiState.value.fieldErrors
        )
        assertEquals(0, repository.saveCount)
    }

    @Test
    fun `rating out of range shows the rating error`() {
        val repository = FakeMovieRepository()
        val vm = viewModel(repository)

        vm.onTitleChanged("Dune")
        vm.onRatingChanged(11)
        vm.onSaveRequested()

        assertEquals(
            mapOf(MovieEditField.RATING to "Rating must be a whole number from 1 to 10."),
            vm.uiState.value.fieldErrors
        )
        assertEquals(0, repository.saveCount)
    }

    @Test
    fun `future date watched shows the date error`() {
        val repository = FakeMovieRepository()
        val vm = viewModel(repository)

        vm.onTitleChanged("Dune")
        vm.onDateWatchedChanged(today.plusDays(1))
        vm.onSaveRequested()

        assertEquals(
            mapOf(MovieEditField.DATE_WATCHED to "Date watched cannot be in the future."),
            vm.uiState.value.fieldErrors
        )
        assertEquals(0, repository.saveCount)
    }

    @Test
    fun `valid save stores the movie and emits SaveCompleted once`() = runTest {
        val repository = FakeMovieRepository()
        val vm = viewModel(repository)

        vm.effects.test {
            vm.onTitleChanged("Past Lives")
            vm.onDirectorChanged("Celine Song")
            vm.onYearChanged("2023")
            vm.onRatingChanged(8)
            vm.onSaveRequested()
            assertEquals(MovieEditEffect.SaveCompleted, awaitItem())
            expectNoEvents()
        }

        val saved = repository.stored.single()
        assertEquals("Past Lives", saved.title)
        assertEquals("Celine Song", saved.director)
        assertEquals(2023, saved.year)
        assertEquals(Rating(8), saved.rating)
        assertEquals(today, saved.dateWatched)
        assertEquals(saved.id, vm.uiState.value.id)
    }

    @Test
    fun `empty year is saved without a year`() {
        val repository = FakeMovieRepository()
        val vm = viewModel(repository)

        vm.onTitleChanged("Dune")
        vm.onSaveRequested()

        assertNull(repository.stored.single().year)
        assertEquals("", repository.stored.single().director)
    }

    @Test
    fun `errors clear on the next successful save`() {
        val repository = FakeMovieRepository()
        val vm = viewModel(repository)

        vm.onSaveRequested()
        assertEquals(setOf(MovieEditField.TITLE), vm.uiState.value.fieldErrors.keys)

        vm.onTitleChanged("Dune")
        vm.onSaveRequested()

        assertTrue(vm.uiState.value.fieldErrors.isEmpty())
        assertEquals(1, repository.saveCount)
    }

    @Test
    fun `edit mode loads the stored movie`() {
        val vm = viewModel(FakeMovieRepository(listOf(storedMovie)), movieId = "m7")

        val state = vm.uiState.value
        assertEquals("m7", state.id)
        assertEquals("Arrival", state.title)
        assertEquals("Denis Villeneuve", state.director)
        assertEquals("2016", state.year)
        assertEquals(7, state.rating)
        assertEquals("Linguistics.", state.review)
        assertEquals(LocalDate.of(2025, 2, 22), state.dateWatched)
        assertFalse(state.notFound)
    }

    @Test
    fun `edit mode with no stored year shows an empty year`() {
        val noYear = storedMovie.copy(year = null)
        val vm = viewModel(FakeMovieRepository(listOf(noYear)), movieId = "m7")

        assertEquals("", vm.uiState.value.year)
    }

    @Test
    fun `unknown id shows not found and save does nothing`() = runTest {
        val repository = FakeMovieRepository()
        val vm = viewModel(repository, movieId = "gone")

        assertTrue(vm.uiState.value.notFound)
        vm.effects.test {
            vm.onTitleChanged("Dune")
            vm.onSaveRequested()
            expectNoEvents()
        }
        assertEquals(0, repository.saveCount)
    }

    @Test
    fun `editing keeps the id and clearing the rating saves unrated`() {
        val repository = FakeMovieRepository(listOf(storedMovie))
        val vm = viewModel(repository, movieId = "m7")

        vm.onRatingChanged(null)
        vm.onSaveRequested()

        val saved = repository.stored.single()
        assertEquals("m7", saved.id)
        assertNull(saved.rating)
        assertEquals(2016, saved.year)
    }

    @Test
    fun `tags match the movie entry spec`() {
        assertEquals("movie_edit_title_field", MovieEditTags.TITLE_FIELD)
        assertEquals("movie_edit_director_field", MovieEditTags.DIRECTOR_FIELD)
        assertEquals("movie_edit_year_field", MovieEditTags.YEAR_FIELD)
        assertEquals("movie_edit_date_field", MovieEditTags.DATE_FIELD)
        assertEquals("movie_edit_date_dialog", MovieEditTags.DATE_DIALOG)
        assertEquals("movie_edit_date_confirm_button", MovieEditTags.DATE_CONFIRM_BUTTON)
        assertEquals("movie_edit_rating_slider", MovieEditTags.RATING_SLIDER)
        assertEquals("movie_edit_rating_readout", MovieEditTags.RATING_READOUT)
        assertEquals("movie_edit_rating_clear_button", MovieEditTags.RATING_CLEAR_BUTTON)
        assertEquals("movie_edit_review_field", MovieEditTags.REVIEW_FIELD)
        assertEquals("movie_edit_cancel_button", MovieEditTags.CANCEL_BUTTON)
        assertEquals("movie_edit_save_button", MovieEditTags.SAVE_BUTTON)
        assertEquals("movie_edit_not_found", MovieEditTags.NOT_FOUND)
        assertEquals("movie_edit_not_found_back_button", MovieEditTags.NOT_FOUND_BACK_BUTTON)
        assertEquals(
            listOf(
                "movie_edit_error_title",
                "movie_edit_error_year",
                "movie_edit_error_rating",
                "movie_edit_error_date_watched",
                "movie_edit_error_status"
            ),
            MovieEditField.entries.map(MovieEditTags::error)
        )
    }

    private val poster = "https://image.tmdb.org/t/p/w185/abc.jpg"

    @Test
    fun `add mode has no poster`() {
        assertNull(viewModel().uiState.value.posterUrl)
    }

    @Test
    fun `edit mode holds the stored poster and keeps it when only the review changes`() {
        val repository = FakeMovieRepository(listOf(storedMovie.copy(posterUrl = poster)))
        val vm = viewModel(repository, movieId = "m7")
        assertEquals(poster, vm.uiState.value.posterUrl)

        vm.onReviewChanged("Changed.")
        vm.onSaveRequested()

        assertEquals(poster, repository.stored.single().posterUrl)
        assertEquals("Changed.", repository.stored.single().review)
    }

    @Test
    fun `clearing the poster saves the movie without one`() {
        val repository = FakeMovieRepository(listOf(storedMovie.copy(posterUrl = poster)))
        val vm = viewModel(repository, movieId = "m7")

        vm.onPosterCleared()
        assertNull(vm.uiState.value.posterUrl)
        vm.onSaveRequested()

        assertNull(repository.stored.single().posterUrl)
    }

    @Test
    fun `a stored poster outside the allowlist is dropped on load and not saved back`() {
        val repository =
            FakeMovieRepository(listOf(storedMovie.copy(posterUrl = "https://evil.example/x.jpg")))
        val vm = viewModel(repository, movieId = "m7")
        assertNull(vm.uiState.value.posterUrl)

        vm.onSaveRequested()

        assertNull(repository.stored.single().posterUrl)
    }

    @Test
    fun `poster tags match the movie entry spec`() {
        assertEquals("movie_edit_poster", MovieEditTags.POSTER)
        assertEquals("movie_edit_poster_clear_button", MovieEditTags.POSTER_CLEAR_BUTTON)
    }

    /** want-to-read task 3.4 (design D13): each save rejection maps to its field and message. */
    @Test
    fun `each save rejection maps to its field and message`() {
        val wishlistMessage = "Want to watch items cannot have a date, rating or comment."
        val expected = mapOf(
            SaveMovieRejection.BLANK_TITLE to (MovieEditField.TITLE to "Title is required."),
            SaveMovieRejection.INVALID_YEAR to
                (MovieEditField.YEAR to "Year must be a whole number from 1888 to 2026."),
            SaveMovieRejection.INVALID_RATING to
                (MovieEditField.RATING to "Rating must be a whole number from 1 to 10."),
            SaveMovieRejection.FUTURE_DATE_WATCHED to
                (MovieEditField.DATE_WATCHED to "Date watched cannot be in the future."),
            SaveMovieRejection.MISSING_DATE_WATCHED to
                (MovieEditField.DATE_WATCHED to "Date watched is required."),
            SaveMovieRejection.WISHLIST_HAS_FINISHED_FIELDS to
                (MovieEditField.STATUS to wishlistMessage),
            SaveMovieRejection.WISHLIST_NOT_ALLOWED to
                (MovieEditField.STATUS to "Lists only hold watched movies.")
        )

        assertEquals(SaveMovieRejection.entries.toSet(), expected.keys)
        expected.forEach { (reason, fieldError) ->
            assertEquals(fieldError, movieEditFieldError(reason, currentYear = 2026))
        }
        assertEquals("movie_edit_error_status", MovieEditTags.error(MovieEditField.STATUS))
    }
}

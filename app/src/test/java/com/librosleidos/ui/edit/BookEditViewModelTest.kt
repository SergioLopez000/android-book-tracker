package com.librosleidos.ui.edit

import app.cash.turbine.test
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookMetadata
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.port.BookMetadataSource
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.GetBookByIdUseCase
import com.librosleidos.domain.usecase.SaveBookRejection
import com.librosleidos.domain.usecase.SaveBookUseCase
import com.librosleidos.domain.usecase.SearchBookMetadataUseCase
import com.librosleidos.ui.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Task 6.2 (design: Data Flow — `BookEditRoute → BookEditViewModel →
 * SearchBookMetadataUseCase → BookMetadataSource`, `pick result → fields
 * prefill (still editable) → SaveBookUseCase`). Spec: "Autofill Editable
 * Fields", "Add Book via Metadata Lookup", book-entry "Validate 1–10 Rating"
 * and "Optional Rating" (design D2), rating-scale "Unrated book opens
 * empty", "Edit Existing Book".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BookEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeBookMetadataSource(
        private val result: Result<List<BookMetadata>> = Result.success(emptyList())
    ) : BookMetadataSource {
        override suspend fun search(query: String): Result<List<BookMetadata>> = result
    }

    private val duneMetadata = BookMetadata(title = "Dune", author = "Frank Herbert", coverUrl = "https://covers/dune.jpg")

    private val existingBook = Book(
        id = "7",
        title = "Neuromancer",
        author = "William Gibson",
        coverUrl = null,
        rating = Rating(8),
        review = "Classic cyberpunk.",
        dateFinished = LocalDate.of(2026, 1, 10)
    )

    private fun viewModel(
        repository: FakeBookRepository = FakeBookRepository(),
        metadataSource: BookMetadataSource = FakeBookMetadataSource(),
        bookId: String? = null
    ) = BookEditViewModel(
        saveBook = SaveBookUseCase(repository),
        searchMetadata = SearchBookMetadataUseCase(metadataSource),
        getBookById = GetBookByIdUseCase(repository),
        bookId = bookId
    )

    @Test
    fun `initial state for a new book has no id and empty fields`() = runTest {
        val vm = viewModel()

        vm.uiState.test {
            val state = awaitItem()
            assertNull(state.id)
            assertEquals("", state.title)
            assertNull(state.rating)
        }
    }

    @Test
    fun `constructing with an existing book id prefills fields from GetBookByIdUseCase`() = runTest {
        val repository = FakeBookRepository(seed = listOf(existingBook))
        val vm = viewModel(repository = repository, bookId = "7")

        vm.uiState.test {
            // `UnconfinedTestDispatcher` runs the init block's load eagerly,
            // synchronously, before this collector attaches — so the first
            // (and only relevant) item already carries the loaded book.
            val loaded = awaitItem()
            assertEquals("7", loaded.id)
            assertEquals("Neuromancer", loaded.title)
            assertEquals("William Gibson", loaded.author)
            assertEquals(8, loaded.rating)
            assertEquals("Classic cyberpunk.", loaded.review)
            assertEquals(LocalDate.of(2026, 1, 10), loaded.dateFinished)
        }
    }

    @Test
    fun `search request calls SearchBookMetadataUseCase and exposes results`() = runTest {
        val vm = viewModel(metadataSource = FakeBookMetadataSource(Result.success(listOf(duneMetadata))))

        vm.uiState.test {
            awaitItem() // initial
            vm.onSearchQueryChanged("dune")
            awaitItem() // query text updated
            vm.onSearchRequested()
            assertEquals(SearchState.Loading, awaitItem().search)
            val state = awaitItem()
            assertEquals(SearchState.Results(listOf(duneMetadata)), state.search)
        }
    }

    @Test
    fun `selecting a search result prefills title, author and cover while staying editable`() = runTest {
        val vm = viewModel(metadataSource = FakeBookMetadataSource(Result.success(listOf(duneMetadata))))

        vm.uiState.test {
            awaitItem()
            vm.onResultSelected(duneMetadata)
            val state = awaitItem()
            assertEquals("Dune", state.title)
            assertEquals("Frank Herbert", state.author)
            assertEquals("https://covers/dune.jpg", state.coverUrl)
            assertEquals(SearchState.Idle, state.search)

            // still editable after prefill
            vm.onTitleChanged("Dune (Deluxe Edition)")
            assertEquals("Dune (Deluxe Edition)", awaitItem().title)
        }
    }

    @Test
    fun `save runs SaveBookUseCase and emits SaveCompleted on success`() = runTest {
        val vm = viewModel()

        vm.effects.test {
            vm.onTitleChanged("Dune")
            vm.onAuthorChanged("Frank Herbert")
            vm.onRatingChanged(9)
            vm.onSaveRequested()

            assertEquals(BookEditEffect.SaveCompleted, awaitItem())
        }
    }

    @Test
    fun `a stored unrated book opens with an empty rating`() = runTest {
        val repository = FakeBookRepository(seed = listOf(existingBook.copy(rating = null)))
        val vm = viewModel(repository = repository, bookId = "7")

        vm.uiState.test {
            val loaded = awaitItem()
            assertEquals("Neuromancer", loaded.title)
            assertNull(loaded.rating)
        }
    }

    @Test
    fun `a stored book rated 7 opens with rating 7`() = runTest {
        val repository = FakeBookRepository(seed = listOf(existingBook.copy(rating = Rating(7))))
        val vm = viewModel(repository = repository, bookId = "7")

        vm.uiState.test { assertEquals(7, awaitItem().rating) }
    }

    @Test
    fun `saving without a rating stores the book unrated and shows no error`() = runTest {
        val repository = FakeBookRepository()
        val vm = viewModel(repository = repository)

        vm.effects.test {
            vm.onTitleChanged("Dune")
            vm.onSaveRequested()
            assertEquals(BookEditEffect.SaveCompleted, awaitItem())
        }

        val state = vm.uiState.value
        assertEquals(emptyMap<BookEditField, String>(), state.fieldErrors)
        assertEquals(false, state.isSaving)
        val stored = repository.findById(state.id!!)
        assertEquals("Dune", stored?.title)
        assertNull(stored?.rating)
    }

    @Test
    fun `clearing the rating of a rated book and saving stores it unrated`() = runTest {
        val repository = FakeBookRepository(seed = listOf(existingBook))
        val vm = viewModel(repository = repository, bookId = "7")

        vm.effects.test {
            vm.onRatingChanged(null)
            vm.onSaveRequested()
            assertEquals(BookEditEffect.SaveCompleted, awaitItem())
        }

        assertNull(repository.findById("7")?.rating)
    }

    @Test
    fun `an out-of-range rating blocks save with the whole-number message`() = runTest {
        val repository = FakeBookRepository()
        val vm = viewModel(repository = repository)

        vm.uiState.test {
            awaitItem()
            vm.onTitleChanged("Dune")
            awaitItem()
            vm.onRatingChanged(11)
            awaitItem()
            vm.onSaveRequested()
            // onSaveRequested emits twice: isSaving=true first, then the
            // rejected outcome with fieldErrors set (same shape as PR5's
            // documented two-step emission through a launched coroutine).
            awaitItem()
            val state = awaitItem()
            assertEquals(
                mapOf(BookEditField.RATING to "Rating must be a whole number from 1 to 10."),
                state.fieldErrors
            )
            assertEquals(false, state.isSaving)
        }
        val stored = repository.observe(BookSort.DATE_FINISHED_DESC, null, null).first()
        assertEquals(emptyList<Book>(), stored)
    }

    @Test
    fun `unknown book id emits NotFound without crashing`() = runTest {
        val vm = viewModel(repository = FakeBookRepository(seed = listOf(existingBook)), bookId = "missing")

        vm.uiState.test {
            val state = awaitItem()
            assertTrue(state.notFound)
            assertEquals("", state.title)
        }
    }

    @Test
    fun `existing book id does not report NotFound`() = runTest {
        val vm = viewModel(repository = FakeBookRepository(seed = listOf(existingBook)), bookId = "7")

        vm.uiState.test { assertEquals(false, awaitItem().notFound) }
    }

    @Test
    fun `save on a NotFound screen does not write anything`() = runTest {
        val repository = FakeBookRepository(seed = listOf(existingBook))
        val vm = viewModel(repository = repository, bookId = "missing")

        vm.onTitleChanged("Ghost")
        vm.onRatingChanged(8)
        vm.onSaveRequested()

        assertNull(repository.findById("missing"))
        assertEquals("Neuromancer", repository.findById("7")?.title)
        vm.uiState.test { assertEquals(false, awaitItem().isSaving) }
    }

    @Test
    fun `saving an edited book preserves its string id`() = runTest {
        val uuid = "3f2b8c1e-9a4d-4f6b-8e21-5c7d0a9b1234"
        val repository = FakeBookRepository(seed = listOf(existingBook.copy(id = uuid)))
        val vm = viewModel(repository = repository, bookId = uuid)

        vm.effects.test {
            vm.onTitleChanged("Neuromancer (2nd ed.)")
            vm.onSaveRequested()
            assertEquals(BookEditEffect.SaveCompleted, awaitItem())
        }

        assertEquals("Neuromancer (2nd ed.)", repository.findById(uuid)?.title)
        vm.uiState.test { assertEquals(uuid, awaitItem().id) }
    }

    // List scope (spec shared-book-lists: Equal Members; design D12): the same ViewModel runs over a list's
    // book repository, so edits and additions land in the list and never in the personal library.

    @Test
    fun `editing a book inside a list changes the list copy only`() = runTest {
        val personal = FakeBookRepository(seed = listOf(existingBook))
        val listBooks = FakeBookRepository(seed = listOf(existingBook))
        val vm = viewModel(repository = listBooks, bookId = "7")

        vm.effects.test {
            vm.onTitleChanged("Neuromancer (list)")
            vm.onSaveRequested()
            assertEquals(BookEditEffect.SaveCompleted, awaitItem())
        }

        assertEquals("Neuromancer (list)", listBooks.findById("7")?.title)
        assertEquals("Neuromancer", personal.findById("7")?.title)
    }

    @Test
    fun `adding a book inside a list stores it in the list`() = runTest {
        val listBooks = FakeBookRepository()
        val vm = viewModel(repository = listBooks)

        vm.effects.test {
            vm.onTitleChanged("Dune")
            vm.onRatingChanged(9)
            vm.onSaveRequested()
            assertEquals(BookEditEffect.SaveCompleted, awaitItem())
        }

        val id = vm.uiState.value.id!!
        assertEquals("Dune", listBooks.findById(id)?.title)
    }

    /** want-to-read task 3.4 (design D13): every save rejection maps to its field and exact message. */
    @Test
    fun `each save rejection maps to its field and message`() {
        val expected = mapOf(
            SaveBookRejection.BLANK_TITLE to (BookEditField.TITLE to "Title is required."),
            SaveBookRejection.INVALID_RATING to
                (BookEditField.RATING to "Rating must be a whole number from 1 to 10."),
            SaveBookRejection.FUTURE_DATE_FINISHED to
                (BookEditField.DATE_FINISHED to "Date finished cannot be in the future."),
            SaveBookRejection.MISSING_DATE_FINISHED to
                (BookEditField.DATE_FINISHED to "Date finished is required."),
            SaveBookRejection.WISHLIST_HAS_FINISHED_FIELDS to
                (BookEditField.STATUS to "Want to read items cannot have a date, rating or comment."),
            SaveBookRejection.WISHLIST_NOT_ALLOWED to
                (BookEditField.STATUS to "Lists only hold read books.")
        )

        assertEquals(SaveBookRejection.entries.toSet(), expected.keys)
        expected.forEach { (reason, fieldError) -> assertEquals(fieldError, bookEditFieldError(reason)) }
        assertEquals("book_edit_error_status", BookEditTags.error(BookEditField.STATUS))
    }
}

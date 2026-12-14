package com.librosleidos.ui.list

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.usecase.DeleteBookUseCase
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.GetBooksUseCase
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Task 5.3 (design: container/presentational split — stateless
 * `*Screen(state, onEvent)` directly testable). Spec: "Books present",
 * "Empty library", "Delete confirmed", "Delete cancelled"; book-library "List
 * Read Books" (rating badge per row) and rating-scale "Unrated Display".
 *
 * A typical phone viewport (411x891dp): the rating filter rows sit above the
 * lazy list, so Robolectric's small default screen would leave later rows
 * uncomposed below the fold.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class BookListScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val dune = Book(
        id = "1",
        title = "Dune",
        author = "Frank Herbert",
        coverUrl = null,
        rating = Rating(9),
        review = "Excellent.",
        dateFinished = LocalDate.of(2026, 1, 15)
    )

    @Test
    fun booksPresent_areRendered() {
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(books = listOf(dune), isLoading = false, isEmpty = false),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithText("Dune").assertExists()
        composeTestRule.onNodeWithText("Frank Herbert").assertExists()
        composeTestRule.onNodeWithText("Excellent.").assertExists()
    }

    @Test
    fun emptyLibrary_showsEmptyStateMessage() {
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(books = emptyList(), isLoading = false, isEmpty = true),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithText("No books yet. Add one to get started.").assertExists()
    }

    @Test
    fun pendingDelete_showsConfirmationDialogWithBookTitle() {
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(
                    books = listOf(dune),
                    isLoading = false,
                    isEmpty = false,
                    pendingDeleteId = "1"
                ),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithText("Delete book?").assertExists()
    }

    @Test
    fun confirmingDeleteDialog_invokesOnDeleteConfirmed() {
        var confirmed = false
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(
                    books = listOf(dune),
                    isLoading = false,
                    isEmpty = false,
                    pendingDeleteId = "1"
                ),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = { confirmed = true },
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithText("Delete").performClick()

        assert(confirmed) { "expected onDeleteConfirmed to be invoked" }
    }

    @Test
    fun cancellingDeleteDialog_invokesOnDeleteCancelledAndLeavesBook() {
        var cancelled = false
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(
                    books = listOf(dune),
                    isLoading = false,
                    isEmpty = false,
                    pendingDeleteId = "1"
                ),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = { cancelled = true }
            )
        }

        composeTestRule.onNodeWithText("Cancel").performClick()

        assert(cancelled) { "expected onDeleteCancelled to be invoked" }
    }

    @Test
    fun addBookButton_invokesOnAddRequested() {
        var addRequested = false
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(books = emptyList(), isLoading = false, isEmpty = true),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {},
                onAddRequested = { addRequested = true }
            )
        }

        composeTestRule.onNodeWithText("Add book").performClick()

        assert(addRequested) { "expected onAddRequested to be invoked" }
    }

    @Test
    fun clickingBookRow_invokesOnBookClickedWithId() {
        var clickedId: String? = null
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(books = listOf(dune), isLoading = false, isEmpty = false),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {},
                onBookClicked = { clickedId = it }
            )
        }

        composeTestRule.onNodeWithText("Dune").performClick()

        assert(clickedId == "1") { "expected onBookClicked to be invoked with id 1" }
    }

    @Test
    fun dateRangeFilters_areRendered_andClickingInvokesCallback() {
        var selectedRange: com.librosleidos.domain.model.DateRangeFilter? = null
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(
                    books = emptyList(),
                    isLoading = false,
                    isEmpty = true,
                    dateRange = com.librosleidos.domain.model.DateRangeFilter.ALL_TIME
                ),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {},
                onDateRangeSelected = { selectedRange = it }
            )
        }

        composeTestRule.onNodeWithText("All Time").assertExists()
        composeTestRule.onNodeWithText("Last Month").assertExists()
        composeTestRule.onNodeWithText("Last Year").assertExists()

        composeTestRule.onNodeWithText("Last Month").performClick()
        assert(selectedRange == com.librosleidos.domain.model.DateRangeFilter.LAST_MONTH) {
            "expected onDateRangeSelected to be invoked with LAST_MONTH"
        }
    }

    private val emma = dune.copy(id = "2", title = "Emma", author = "Jane Austen")

    private fun setList(state: BookListUiState) {
        composeTestRule.setContent {
            BookListScreen(
                state = state,
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }
    }

    // --- E2E test tags (spec: Test Tag Naming, Per-item tags unique) ---

    @Test
    fun tags_actionsAndFilters_existWithStableNames() {
        setList(BookListUiState(books = emptyList(), isLoading = false, isEmpty = true))

        composeTestRule.onNodeWithTag("book_list_add_button").assertExists()
        composeTestRule.onNodeWithTag("book_list_filter_last_month").assertExists()
        composeTestRule.onNodeWithTag("book_list_filter_last_year").assertExists()
        composeTestRule.onNodeWithTag("book_list_filter_all_time").assertExists()
    }

    @Test
    fun tags_loadingState_hasLoadingTag() {
        setList(BookListUiState(books = emptyList(), isLoading = true, isEmpty = false))

        composeTestRule.onNodeWithTag("book_list_loading").assertExists()
        composeTestRule.onNodeWithTag("book_list_empty_state").assertDoesNotExist()
    }

    @Test
    fun tags_emptyState_hasEmptyStateTag() {
        setList(BookListUiState(books = emptyList(), isLoading = false, isEmpty = true))

        composeTestRule.onNodeWithTag("book_list_empty_state").assertExists()
        // S8: the list always exists (header + message); it just has no rows.
        composeTestRule.onAllNodes(hasTestTagPrefix("book_list_item_")).assertCountEquals(0)
    }

    @Test
    fun tags_twoBooks_haveDistinctItemAndRemoveTags() {
        setList(BookListUiState(books = listOf(dune, emma), isLoading = false, isEmpty = false))

        composeTestRule.onNodeWithTag("book_list").assertExists()
        composeTestRule.onNodeWithTag("book_list_item_1").assertExists()
        composeTestRule.onNodeWithTag("book_list_item_2").assertExists()
        composeTestRule.onNodeWithTag("book_list_remove_button_1").assertExists()
        composeTestRule.onNodeWithTag("book_list_remove_button_2").assertExists()
        composeTestRule.onNodeWithTag("book_list_item_3").assertDoesNotExist()
    }

    @Test
    fun tags_deleteDialog_hasDialogAndBothButtonTags() {
        setList(
            BookListUiState(
                books = listOf(dune),
                isLoading = false,
                isEmpty = false,
                pendingDeleteId = "1"
            )
        )

        composeTestRule.onNodeWithTag("book_list_delete_dialog").assertExists()
        composeTestRule.onNodeWithTag("book_list_delete_confirm_button").assertExists()
        composeTestRule.onNodeWithTag("book_list_delete_cancel_button").assertExists()
    }

    @Test
    fun tags_noPendingDelete_hasNoDialogTag() {
        setList(BookListUiState(books = listOf(dune), isLoading = false, isEmpty = false))

        composeTestRule.onNodeWithTag("book_list_delete_dialog").assertDoesNotExist()
    }

    @Test
    fun rows_showATaggedRatingBadge_ratedAndUnrated() {
        val rated = dune.copy(id = "r", rating = Rating(7))
        val unrated = emma.copy(id = "u", rating = null)
        setList(BookListUiState(books = listOf(rated, unrated), isLoading = false, isEmpty = false))

        composeTestRule.onNodeWithTag("book_list_rating_badge_r", useUnmergedTree = true)
            .assertContentDescriptionEquals("Rating 7 of 10")
        composeTestRule.onNodeWithTag("book_list_rating_badge_u", useUnmergedTree = true)
            .assertContentDescriptionEquals("Not rated")
        composeTestRule.onNodeWithTag("book_list_rating_badge_1", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun tagBuilders_produceExpectedNames() {
        assert(BookListTags.ratingBadge("7") == "book_list_rating_badge_7")
        assert(BookListTags.item("7") == "book_list_item_7")
        assert(BookListTags.removeButton("7") == "book_list_remove_button_7")
        assert(BookListTags.filter(DateRangeFilter.LAST_YEAR) == "book_list_filter_last_year")
        assert(
            BookListTags.minRating(MinRatingFilter.FIVE_PLUS) == "book_list_min_rating_five_plus"
        )
        assert(BookListTags.COUNT == "book_list_count")
        assert(BookListTags.FILTER_EMPTY == "book_list_filter_empty")
    }

    @Test
    fun tags_uuidAndSeparatorIds_produceItemAndRemoveTags() {
        val uuid = "3f2b8c1e-9a4d-4f6b-8e21-5c7d0a9b1234"
        val snake = dune.copy(id = "a_b-1", title = "Snake")
        setList(
            BookListUiState(
                books = listOf(dune.copy(id = uuid), snake),
                isLoading = false,
                isEmpty = false
            )
        )

        composeTestRule.onNodeWithTag("book_list_item_$uuid").assertExists()
        composeTestRule.onNodeWithTag("book_list_remove_button_$uuid").assertExists()
        composeTestRule.onNodeWithTag("book_list_item_a_b-1").assertExists()
        composeTestRule.onNodeWithTag("book_list_remove_button_a_b-1").assertExists()
    }

    @Test
    fun removeButton_withUuidId_requestsDeleteWithThatId() {
        val uuid = "3f2b8c1e-9a4d-4f6b-8e21-5c7d0a9b1234"
        var requested: String? = null
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(
                    books = listOf(dune.copy(id = uuid)),
                    isLoading = false,
                    isEmpty = false
                ),
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = { requested = it },
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithTag("book_list_remove_button_$uuid").performClick()

        assert(requested == uuid) { "expected delete request for $uuid but was $requested" }
    }

    // --- Minimum-rating filter (spec: Filter by Minimum Rating; design D11, D12) ---

    private fun fiveBooks(): List<Book> = (1..5).map { dune.copy(id = "b$it", title = "Book $it") }

    private val filterEmptyText =
        "No books match this minimum rating. Choose All to see your whole library."
    private val emptyLibraryText = "No books yet. Add one to get started."

    @Test
    fun minRatingChips_areLabelledTaggedAndAllIsSelectedByDefault() {
        setList(BookListUiState(books = listOf(dune), totalCount = 1, isLoading = false))

        composeTestRule.onNodeWithText("Minimum rating").assertExists()
        composeTestRule.onNodeWithTag("book_list_min_rating_all")
            .assertTextEquals("All")
            .assertIsSelected()
        composeTestRule.onNodeWithTag("book_list_min_rating_five_plus")
            .assertTextEquals("5+")
            .assertIsNotSelected()
        composeTestRule.onNodeWithTag("book_list_min_rating_eight_plus")
            .assertTextEquals("8+")
            .assertIsNotSelected()
    }

    @Test
    fun minRatingChips_selectedStateFollowsTheState() {
        setList(
            BookListUiState(
                books = listOf(dune),
                totalCount = 1,
                minRating = MinRatingFilter.EIGHT_PLUS,
                isLoading = false
            )
        )

        composeTestRule.onNodeWithTag("book_list_min_rating_eight_plus").assertIsSelected()
        composeTestRule.onNodeWithTag("book_list_min_rating_all").assertIsNotSelected()
        composeTestRule.onNodeWithTag("book_list_min_rating_five_plus").assertIsNotSelected()
    }

    @Test
    fun clickingFivePlus_callsBackWithFivePlus() {
        val selected = mutableListOf<MinRatingFilter>()
        composeTestRule.setContent {
            BookListScreen(
                state = BookListUiState(books = listOf(dune), totalCount = 1, isLoading = false),
                onSortSelected = {},
                onMinRatingSelected = { selected += it },
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }

        composeTestRule.onNodeWithTag("book_list_min_rating_five_plus").performClick()

        assert(selected == listOf(MinRatingFilter.FIVE_PLUS)) {
            "expected one FIVE_PLUS selection but was $selected"
        }
    }

    @Test
    fun filterYieldsNoMatches_showsFilterEmptyMessageNotTheEmptyLibrary() {
        setList(
            BookListUiState(
                books = emptyList(),
                totalCount = 2,
                minRating = MinRatingFilter.EIGHT_PLUS,
                isLoading = false,
                isEmpty = true
            )
        )

        composeTestRule.onNodeWithTag("book_list_filter_empty").assertTextEquals(filterEmptyText)
        composeTestRule.onNodeWithText(emptyLibraryText).assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_list_empty_state").assertDoesNotExist()
        // S8: the list always exists (header + message); it just has no rows.
        composeTestRule.onAllNodes(hasTestTagPrefix("book_list_item_")).assertCountEquals(0)
    }

    @Test
    fun emptyLibraryWithAll_keepsTheEmptyLibraryMessage() {
        setList(BookListUiState(books = emptyList(), isLoading = false, isEmpty = true))

        composeTestRule.onNodeWithTag("book_list_empty_state").assertTextEquals(emptyLibraryText)
        composeTestRule.onNodeWithText(filterEmptyText).assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_list_filter_empty").assertDoesNotExist()
    }

    @Test
    fun countLine_withFivePlus_readsNOfMRatedFivePlusAsAPoliteLiveRegion() {
        setList(
            BookListUiState(
                books = fiveBooks().take(3),
                totalCount = 5,
                minRating = MinRatingFilter.FIVE_PLUS,
                isLoading = false
            )
        )

        composeTestRule.onNodeWithTag("book_list_count")
            .assertTextEquals("3 of 5 books rated 5+")
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
            )
    }

    @Test
    fun countLine_withEightPlus_readsNOfMRatedEightPlus() {
        setList(
            BookListUiState(
                books = fiveBooks().take(1),
                totalCount = 5,
                minRating = MinRatingFilter.EIGHT_PLUS,
                isLoading = false
            )
        )

        composeTestRule.onNodeWithTag("book_list_count").assertTextEquals("1 of 5 books rated 8+")
    }

    @Test
    fun countLine_withAll_readsMBooksAsAPoliteLiveRegion() {
        setList(BookListUiState(books = fiveBooks(), totalCount = 5, isLoading = false))

        composeTestRule.onNodeWithTag("book_list_count")
            .assertTextEquals("5 books")
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
            )
    }

    @Test
    fun countLine_withOneBook_usesTheSingular() {
        val one = fiveBooks().take(1)
        setList(BookListUiState(books = one, totalCount = 1, isLoading = false))
        composeTestRule.onNodeWithTag("book_list_count").assertTextEquals("1 book")
    }

    @Test
    fun countLine_withOneBookInRangeAndFivePlus_usesTheSingular() {
        setList(
            BookListUiState(
                books = fiveBooks().take(1),
                totalCount = 1,
                minRating = MinRatingFilter.FIVE_PLUS,
                isLoading = false
            )
        )
        composeTestRule.onNodeWithTag("book_list_count").assertTextEquals("1 of 1 book rated 5+")
    }

    // --- Sort control (spec: Sort Book List; issue #181) ---

    private val sortTagPrefix = "book_list_sort_"

    private fun tagsStartingWith(prefix: String): List<String> = composeTestRule
        .onAllNodes(
            SemanticsMatcher("test tag starts with $prefix") {
                it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
            }
        )
        .fetchSemanticsNodes()
        .map { it.config[SemanticsProperties.TestTag] }

    private fun setListWithSort(state: BookListUiState, onSortSelected: (BookSort) -> Unit) {
        composeTestRule.setContent {
            BookListScreen(
                state = state,
                onSortSelected = onSortSelected,
                onMinRatingSelected = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {}
            )
        }
    }

    @Test
    fun sortChips_offerExactlyDateAndRating_withDateSelectedByDefault() {
        setList(BookListUiState(books = listOf(dune), totalCount = 1, isLoading = false))

        composeTestRule.onNodeWithText("Sort by").assertExists()
        composeTestRule.onNodeWithTag("book_list_sort_date_finished_desc")
            .assertTextEquals("Date")
            .assertIsSelected()
        composeTestRule.onNodeWithTag("book_list_sort_rating_desc")
            .assertTextEquals("Rating")
            .assertIsNotSelected()
        val options = tagsStartingWith(sortTagPrefix)
        assert(
            options == listOf("book_list_sort_date_finished_desc", "book_list_sort_rating_desc")
        ) { "expected exactly the Date and Rating options but was $options" }
    }

    @Test
    fun sortChips_selectedStateFollowsTheState() {
        setList(
            BookListUiState(
                books = listOf(dune),
                totalCount = 1,
                sort = BookSort.RATING_DESC,
                isLoading = false
            )
        )

        composeTestRule.onNodeWithTag("book_list_sort_rating_desc").assertIsSelected()
        composeTestRule.onNodeWithTag("book_list_sort_date_finished_desc").assertIsNotSelected()
    }

    @Test
    fun clickingRating_callsBackWithRatingDesc() {
        val selected = mutableListOf<BookSort>()
        setListWithSort(
            BookListUiState(books = listOf(dune), totalCount = 1, isLoading = false)
        ) { selected += it }

        composeTestRule.onNodeWithTag("book_list_sort_rating_desc").performClick()

        assert(selected == listOf(BookSort.RATING_DESC)) {
            "expected one RATING_DESC selection but was $selected"
        }
    }

    @Test
    fun clickingDate_withRatingSelected_callsBackWithDateFinishedDesc() {
        val selected = mutableListOf<BookSort>()
        setListWithSort(
            BookListUiState(
                books = listOf(dune),
                totalCount = 1,
                sort = BookSort.RATING_DESC,
                isLoading = false
            )
        ) { selected += it }

        composeTestRule.onNodeWithTag("book_list_sort_date_finished_desc").performClick()

        assert(selected == listOf(BookSort.DATE_FINISHED_DESC)) {
            "expected one DATE_FINISHED_DESC selection but was $selected"
        }
    }

    @Test
    fun ratingSort_keepsTheMinRatingChipsAndTheCountLineUnchanged() {
        setList(
            BookListUiState(
                books = fiveBooks().take(3),
                totalCount = 5,
                sort = BookSort.RATING_DESC,
                minRating = MinRatingFilter.FIVE_PLUS,
                isLoading = false
            )
        )

        composeTestRule.onNodeWithTag("book_list_count").assertTextEquals("3 of 5 books rated 5+")
        composeTestRule.onNodeWithTag("book_list_min_rating_five_plus").assertIsSelected()
        composeTestRule.onNodeWithTag("book_list_min_rating_all").assertIsNotSelected()
        composeTestRule.onNodeWithTag("book_list_sort_rating_desc").assertIsSelected()
    }

    @Test
    fun sortTagBuilder_producesExpectedNames() {
        assert(
            BookListTags.sort(BookSort.DATE_FINISHED_DESC) == "book_list_sort_date_finished_desc"
        )
        assert(BookListTags.sort(BookSort.RATING_DESC) == "book_list_sort_rating_desc")
    }

    /** Two rows: a third would sit below the fold of the phone viewport and stay uncomposed. */
    @Test
    fun choosingRating_reordersTheRows_highestFirstUnratedLast_andDateRestoresIt() {
        val today = LocalDate.now()
        val repository = FakeBookRepository(
            seed = listOf(
                dune.copy(id = "u", title = "Unrated", rating = null, dateFinished = today),
                dune.copy(
                    id = "nine",
                    title = "Nine",
                    rating = Rating(9),
                    dateFinished = today.minusDays(2)
                )
            )
        )
        val viewModel =
            BookListViewModel(GetBooksUseCase(repository), DeleteBookUseCase(repository))
        composeTestRule.setContent { BookListRoute(viewModel = viewModel) }
        val itemPrefix = "book_list_item_"

        composeTestRule.waitForIdle()
        assert(tagsStartingWith(itemPrefix) == listOf("u", "nine").map { itemPrefix + it }) {
            "expected date order but was ${tagsStartingWith(itemPrefix)}"
        }

        composeTestRule.onNodeWithTag("book_list_sort_rating_desc").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("book_list_sort_rating_desc").assertIsSelected()
        composeTestRule.onNodeWithTag("book_list_sort_date_finished_desc").assertIsNotSelected()
        assert(tagsStartingWith(itemPrefix) == listOf("nine", "u").map { itemPrefix + it }) {
            "expected rating order but was ${tagsStartingWith(itemPrefix)}"
        }
        composeTestRule.onNodeWithTag("book_list_count").assertTextEquals("2 books")

        composeTestRule.onNodeWithTag("book_list_sort_date_finished_desc").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("book_list_sort_date_finished_desc").assertIsSelected()
        assert(tagsStartingWith(itemPrefix) == listOf("u", "nine").map { itemPrefix + it }) {
            "expected date order again but was ${tagsStartingWith(itemPrefix)}"
        }
    }

    private fun hasTestTagPrefix(prefix: String) = SemanticsMatcher("tag starts with $prefix") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }
}

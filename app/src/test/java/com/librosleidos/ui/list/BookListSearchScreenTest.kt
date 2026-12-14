package com.librosleidos.ui.list

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Rating
import com.librosleidos.ui.components.SearchTags
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Tasks 2.3.1 / 2.3.2 (design D9, D11) on the stateless [BookListScreen].
 * Spec: book-library "Search the Library" (Count line with All, Count line
 * with a minimum rating, No matches with a minimum rating), "Filter by
 * Minimum Rating" (count line and filter-empty message with a blank query),
 * book-search "No-Matches Message" (Nothing matches). S5, S6.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class BookListSearchScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val dune = Book(
        id = "1",
        title = "Dune",
        author = "Frank Herbert",
        coverUrl = null,
        rating = Rating(9),
        review = "",
        dateFinished = LocalDate.of(2026, 1, 15)
    )

    private fun fiveBooks(): List<Book> = (1..5).map { dune.copy(id = "b$it", title = "Book $it") }

    private val filterEmptyText =
        "No books match this minimum rating. Choose All to see your whole library."
    private val emptyLibraryText = "No books yet. Add one to get started."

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

    private val noMatchesText = "No books match your search."

    @Test
    fun countLine_searchingWithAll_readsNOfMMatchingAsAPoliteLiveRegion() {
        setList(
            BookListUiState(
                books = fiveBooks().take(2),
                totalCount = 5,
                isLoading = false,
                isSearchActive = true
            )
        )

        composeTestRule.onNodeWithTag("book_list_count")
            .assertTextEquals("2 of 5 books matching the search")
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
            )
    }

    @Test
    fun countLine_searchingWithAMinimum_readsNOfMRatedMatching() {
        setList(
            BookListUiState(
                books = fiveBooks().take(1),
                totalCount = 5,
                minRating = MinRatingFilter.FIVE_PLUS,
                isLoading = false,
                isSearchActive = true
            )
        )
        composeTestRule.onNodeWithTag("book_list_count")
            .assertTextEquals("1 of 5 books rated 5+ matching the search")
    }

    @Test
    fun countLine_searchingWithEightPlus_readsRatedEightPlusMatching() {
        setList(
            BookListUiState(
                books = fiveBooks().take(2),
                totalCount = 5,
                minRating = MinRatingFilter.EIGHT_PLUS,
                isLoading = false,
                isSearchActive = true
            )
        )
        composeTestRule.onNodeWithTag("book_list_count")
            .assertTextEquals("2 of 5 books rated 8+ matching the search")
    }

    @Test
    fun countLine_searchingOneOfOne_usesTheSingular() {
        setList(
            BookListUiState(
                books = fiveBooks().take(1),
                totalCount = 1,
                isLoading = false,
                isSearchActive = true
            )
        )
        composeTestRule.onNodeWithTag("book_list_count")
            .assertTextEquals("1 of 1 book matching the search")
    }

    @Test
    fun noMatchesWithEightPlus_showsTheSearchMessageOnly() {
        setList(
            BookListUiState(
                books = emptyList(),
                totalCount = 3,
                minRating = MinRatingFilter.EIGHT_PLUS,
                isLoading = false,
                isEmpty = true,
                isSearchActive = true
            )
        )

        composeTestRule.onNodeWithTag("book_list_search_empty").assertTextEquals(noMatchesText)
        composeTestRule.onNodeWithText(filterEmptyText).assertDoesNotExist()
        composeTestRule.onNodeWithText(emptyLibraryText).assertDoesNotExist()
        // S8: the list always exists (header + message); it just has no rows.
        composeTestRule.onAllNodes(hasTestTagPrefix("book_list_item_")).assertCountEquals(0)
        composeTestRule.onNodeWithTag("book_list_count")
            .assertTextEquals("0 of 3 books rated 8+ matching the search")
    }

    @Test
    fun noMatchesWithAll_winsOverTheEmptyLibraryMessage() {
        setList(
            BookListUiState(
                books = emptyList(),
                totalCount = 0,
                isLoading = false,
                isEmpty = true,
                isSearchActive = true
            )
        )

        composeTestRule.onNodeWithTag("book_list_search_empty").assertTextEquals(noMatchesText)
        composeTestRule.onNodeWithText(emptyLibraryText).assertDoesNotExist()
    }

    @Test
    fun notSearching_noMatchesMessageIsAbsent_andTheOtherEmptyStatesStay() {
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
        composeTestRule.onNodeWithText(noMatchesText).assertDoesNotExist()
        composeTestRule.onNodeWithTag("book_list_count").assertTextEquals("0 of 2 books rated 8+")
    }

    @Test
    fun searching_chipsStillAnnounceTheirSelectedState() {
        setList(
            BookListUiState(
                books = listOf(dune),
                totalCount = 2,
                sort = BookSort.RATING_DESC,
                minRating = MinRatingFilter.EIGHT_PLUS,
                isLoading = false,
                isSearchActive = true
            )
        )

        composeTestRule.onNodeWithTag("book_list_sort_rating_desc").assertIsSelected()
        composeTestRule.onNodeWithTag("book_list_sort_date_finished_desc").assertIsNotSelected()
        composeTestRule.onNodeWithTag("book_list_min_rating_eight_plus").assertIsSelected()
        composeTestRule.onNodeWithTag("book_list_min_rating_all").assertIsNotSelected()
    }

    @Test
    fun searchTags_haveStableNames() {
        assert(BookListTags.SEARCH_BUTTON == "book_list_search_button")
        assert(BookListTags.SEARCH_FIELD == "book_list_search_field")
        assert(BookListTags.SEARCH_CLOSE_BUTTON == "book_list_search_close_button")
        assert(BookListTags.SEARCH_EMPTY == "book_list_search_empty")
        assert(
            BookListTags.SEARCH == SearchTags(
                button = "book_list_search_button",
                field = "book_list_search_field",
                closeButton = "book_list_search_close_button"
            )
        )
    }

    private fun hasTestTagPrefix(prefix: String) = SemanticsMatcher("tag starts with $prefix") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }
}

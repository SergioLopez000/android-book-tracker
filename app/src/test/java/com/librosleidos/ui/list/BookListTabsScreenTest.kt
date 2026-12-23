package com.librosleidos.ui.list

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Rating
import com.librosleidos.ui.library.LibraryTags
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * want-to-read task 5.3 (design D10, D13) on the stateless [BookListScreen].
 * Spec: book-library "Library Tabs", "Want to Read Tab", "Search Within the
 * Current Tab", "Book Tab Tags", "List Read Books". S7, S9, S14.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class BookListTabsScreenTest {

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

    private fun wish(id: String, title: String, author: String = "Octavia E. Butler") = Book(
        id = id,
        title = title,
        author = author,
        coverUrl = null,
        rating = null,
        review = "",
        dateFinished = null,
        status = EntryStatus.WISHLIST,
        addedAt = Instant.parse("2026-01-05T10:00:00Z")
    )

    private val kindred = wish("k1", "Kindred")

    private val wishlistEmptyText = "Nothing in Want to read yet. Add a book you plan to read."

    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun setList(
        state: BookListUiState,
        onTabSelected: (EntryStatus) -> Unit = {},
        onMarkFinished: (String) -> Unit = {},
        onDeleteRequested: (String) -> Unit = {},
        onBookClicked: (String) -> Unit = {}
    ) {
        composeTestRule.setContent {
            BookListScreen(
                state = state,
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = onDeleteRequested,
                onDeleteConfirmed = {},
                onDeleteCancelled = {},
                onBookClicked = onBookClicked,
                onTabSelected = onTabSelected,
                onMarkFinished = onMarkFinished
            )
        }
    }

    private fun wishlistState(books: List<Book>, total: Int = books.size) = BookListUiState(
        books = books,
        totalCount = total,
        isLoading = false,
        isEmpty = books.isEmpty(),
        status = EntryStatus.WISHLIST
    )

    @Test
    fun tabs_readThenWantToRead_withTabRoleAndReadSelectedByDefault() {
        setList(BookListUiState(books = listOf(dune), totalCount = 1, isLoading = false))

        val read = composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED)
        val wishlist = composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST)
        read.assertTextEquals("Read").assert(isTab).assertIsSelected()
        wishlist.assertTextEquals("Want to read").assert(isTab).assertIsNotSelected()
        assertTrue(
            read.getUnclippedBoundsInRoot().left < wishlist.getUnclippedBoundsInRoot().left
        )
    }

    @Test
    fun tabs_wishlistSelected_isAnnounced_andClicksReportTheStatus() {
        val selected = mutableListOf<EntryStatus>()
        setList(wishlistState(listOf(kindred)), onTabSelected = { selected += it })

        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).assertIsSelected()
        composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED).assertIsNotSelected()
            .performClick()
        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).performClick()

        assertEquals(listOf(EntryStatus.FINISHED, EntryStatus.WISHLIST), selected)
    }

    @Test
    fun wishlistRow_showsCoverTitleAuthorMarkAsReadAndRemove_noBadgeNoDate() {
        setList(wishlistState(listOf(kindred)))

        composeTestRule.onNodeWithContentDescription("No cover available", useUnmergedTree = true)
            .assertExists()
        composeTestRule.onNodeWithText("Kindred").assertExists()
        composeTestRule.onNodeWithText("Octavia E. Butler").assertExists()
        composeTestRule.onNodeWithTag(BookListTags.markFinishedButton("k1"))
            .assertTextEquals("Mark as read")
        composeTestRule.onNodeWithTag(BookListTags.removeButton("k1")).assertTextEquals("Remove")
        composeTestRule.onNodeWithTag(BookListTags.ratingBadge("k1"), useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithText("2026", substring = true).assertDoesNotExist()
    }

    @Test
    fun wishlistRow_actionsReportTheBookId() {
        val marked = mutableListOf<String>()
        val removed = mutableListOf<String>()
        val opened = mutableListOf<String>()
        setList(
            wishlistState(listOf(kindred)),
            onMarkFinished = { marked += it },
            onDeleteRequested = { removed += it },
            onBookClicked = { opened += it }
        )

        composeTestRule.onNodeWithTag(BookListTags.markFinishedButton("k1")).performClick()
        composeTestRule.onNodeWithTag(BookListTags.removeButton("k1")).performClick()
        composeTestRule.onNodeWithTag(BookListTags.item("k1")).performClick()

        assertEquals(listOf("k1"), marked)
        assertEquals(listOf("k1"), removed)
        assertEquals(listOf("k1"), opened)
    }

    @Test
    fun wishlist_hidesDateSortAndRatingControls_keepsAddAndTheCountLine() {
        setList(
            wishlistState(listOf(kindred, wish("b", "Beloved"), wish("a", "Anansi"))).copy(
                minRating = MinRatingFilter.EIGHT_PLUS,
                dateRange = DateRangeFilter.LAST_YEAR
            )
        )

        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).assertTextEquals("Add book")
        composeTestRule.onNodeWithTag(BookListTags.COUNT).assertTextEquals("3 books")
        DateRangeFilter.entries.forEach {
            composeTestRule.onNodeWithTag(BookListTags.filter(it)).assertDoesNotExist()
        }
        BookSort.entries.forEach {
            composeTestRule.onNodeWithTag(BookListTags.sort(it)).assertDoesNotExist()
        }
        MinRatingFilter.entries.forEach {
            composeTestRule.onNodeWithTag(BookListTags.minRating(it)).assertDoesNotExist()
        }
        composeTestRule.onNodeWithText("Minimum rating").assertDoesNotExist()
        composeTestRule.onNodeWithText("Sort by").assertDoesNotExist()
    }

    @Test
    fun wishlist_countLine_singular() {
        setList(wishlistState(listOf(kindred)))

        composeTestRule.onNodeWithTag(BookListTags.COUNT).assertTextEquals("1 book")
    }

    @Test
    fun wishlist_search_countLineReadsNOfMMatchingTheSearch() {
        setList(wishlistState(listOf(kindred), total = 2).copy(isSearchActive = true))

        composeTestRule.onNodeWithTag(BookListTags.COUNT)
            .assertTextEquals("1 of 2 books matching the search")
    }

    @Test
    fun wishlist_searchWithoutMatches_showsTheSearchEmptyMessage() {
        setList(wishlistState(emptyList(), total = 2).copy(isSearchActive = true))

        composeTestRule.onNodeWithTag(BookListTags.SEARCH_EMPTY)
            .assertTextEquals("No books match your search.")
        composeTestRule.onNodeWithText(wishlistEmptyText).assertDoesNotExist()
    }

    @Test
    fun wishlist_empty_showsItsTextWithAdd_evenWithAMinimumKeptForRead() {
        setList(wishlistState(emptyList()).copy(minRating = MinRatingFilter.EIGHT_PLUS))

        composeTestRule.onNodeWithTag(BookListTags.EMPTY_STATE).assertTextEquals(wishlistEmptyText)
        composeTestRule.onNodeWithTag(BookListTags.FILTER_EMPTY).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).assertExists()
    }

    @Test
    fun readTab_keepsItsControlsBadgeAndNoMarkAsRead() {
        setList(BookListUiState(books = listOf(dune), totalCount = 1, isLoading = false))

        composeTestRule.onNodeWithTag(BookListTags.sort(BookSort.DATE_FINISHED_DESC))
            .assertExists()
        composeTestRule.onNodeWithTag(BookListTags.minRating(MinRatingFilter.ALL)).assertExists()
        composeTestRule.onNodeWithTag(BookListTags.filter(DateRangeFilter.ALL_TIME)).assertExists()
        composeTestRule.onNodeWithTag(BookListTags.ratingBadge("1"), useUnmergedTree = true)
            .assertExists()
        composeTestRule.onNodeWithText("2026-01-15").assertExists()
        composeTestRule.onNodeWithTag(BookListTags.markFinishedButton("1")).assertDoesNotExist()
    }

    @Test
    fun tabTags_matchTheSpec_andTheSharedLibraryTags() {
        val book = LibraryTags("book_list")

        assertEquals("book_list_tab_finished", BookListTags.TAB_FINISHED)
        assertEquals("book_list_tab_wishlist", BookListTags.TAB_WISHLIST)
        assertEquals("book_list_mark_finished_button_k1", BookListTags.markFinishedButton("k1"))
        assertEquals(BookListTags.TAB_FINISHED, book.tab(EntryStatus.FINISHED))
        assertEquals(BookListTags.TAB_WISHLIST, book.tab(EntryStatus.WISHLIST))
        assertEquals(BookListTags.markFinishedButton("k1"), book.markFinishedButton("k1"))
    }
}

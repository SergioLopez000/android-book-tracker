package com.librosleidos.ui.list

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.usecase.DeleteBookUseCase
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.GetBooksUseCase
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * want-to-read task 5.4 TRIANGULATE (design D10): the tab lives in the
 * ViewModel, so it survives a recreation of the UI and opening a book, and a
 * new ViewModel starts on Read. Spec: book-library "Library Tabs" (Switch to
 * Want to read, Starts on Read, Tab kept after editing).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class BookListTabsRouteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val dune = Book(
        id = "d",
        title = "Dune",
        author = "Frank Herbert",
        coverUrl = null,
        rating = Rating(9),
        review = "",
        dateFinished = LocalDate.of(2026, 1, 15)
    )
    private val kindred = Book(
        id = "k",
        title = "Kindred",
        author = "Octavia E. Butler",
        coverUrl = null,
        rating = null,
        review = "",
        dateFinished = null,
        status = EntryStatus.WISHLIST,
        addedAt = Instant.parse("2026-01-05T10:00:00Z")
    )

    private val repository = FakeBookRepository(seed = listOf(dune, kindred))

    private fun newViewModel() =
        BookListViewModel(GetBooksUseCase(repository), DeleteBookUseCase(repository))

    @Test
    fun selectingWantToRead_showsOnlyWishlistBooks_andSurvivesARecreation() {
        val viewModel = newViewModel()
        val restoration = StateRestorationTester(composeTestRule)
        restoration.setContent { BookListRoute(viewModel = viewModel) }

        composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED).assertIsSelected()
        composeTestRule.onNodeWithText("Dune").assertExists()
        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).performClick()
        composeTestRule.onNodeWithText("Kindred").assertExists()
        composeTestRule.onNodeWithText("Dune").assertDoesNotExist()

        restoration.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).assertIsSelected()
        composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED).assertIsNotSelected()
        composeTestRule.onNodeWithText("Kindred").assertExists()
    }

    @Test
    fun openingAWishlistBook_keepsTheTab_andANewViewModelStartsOnRead() {
        val opened = mutableListOf<String>()
        val viewModel = newViewModel()
        viewModel.onTabSelected(EntryStatus.WISHLIST)
        composeTestRule.setContent {
            BookListRoute(viewModel = viewModel, onBookClicked = { opened += it })
        }

        composeTestRule.onNodeWithTag(BookListTags.item("k")).performClick()

        assertEquals(listOf("k"), opened)
        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).assertIsSelected()
        assertEquals(EntryStatus.WISHLIST, viewModel.uiState.value.status)
        assertEquals(EntryStatus.FINISHED, newViewModel().uiState.value.status)
    }

    /**
     * want-to-read task 9.1 (design D12): "Add book" reports the selected tab, so the
     * Want to read tab opens the form with "Want to read"; "Mark as read" reports the book.
     * Spec: book-entry "Add Book Manually", "Mark a Book as Read".
     */
    @Test
    fun addReportsTheSelectedTab_andMarkAsReadReportsTheBook() {
        val added = mutableListOf<EntryStatus>()
        val marked = mutableListOf<String>()
        composeTestRule.setContent {
            BookListRoute(
                viewModel = newViewModel(),
                onAddRequested = { added += it },
                onMarkFinished = { marked += it }
            )
        }

        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).performClick()
        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).performClick()
        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).performClick()
        composeTestRule.onNodeWithTag(BookListTags.markFinishedButton("k")).performClick()

        assertEquals(listOf(EntryStatus.FINISHED, EntryStatus.WISHLIST), added)
        assertEquals(listOf("k"), marked)
    }
}

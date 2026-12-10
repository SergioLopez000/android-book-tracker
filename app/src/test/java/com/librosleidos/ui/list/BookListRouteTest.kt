package com.librosleidos.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.usecase.DeleteBookUseCase
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.GetBooksUseCase
import com.librosleidos.ui.components.SearchTopBar
import com.librosleidos.ui.components.TopBarSearchHost
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Task 2.3.1 route level (design D5, D6, D8): [BookListRoute] inside a
 * top-bar host, as `MainActivity` provides it. Spec: book-search "Top-Bar
 * Search Field" (Open the search, Live narrowing, Close clears and restores,
 * System Back closes the search, Opening a book closes the search) and
 * book-library "Search the Library" (Search narrows the library, Count line
 * restored on close, Opening a book keeps the filters and drops the search).
 *
 * A tall viewport keeps every seeded row composed, so absent rows are really
 * filtered out and not just below the fold.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2000dp")
class BookListRouteTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun book(id: String, title: String, author: String, rating: Int?) = Book(
        id = id,
        title = title,
        author = author,
        coverUrl = null,
        rating = rating?.let(::Rating),
        review = "",
        dateFinished = LocalDate.now().minusDays(id.length.toLong())
    )

    private val cien = book("c", "Cien años de soledad", "Gabriel García Márquez", 9)
    private val rayuela = book("rr", "Rayuela", "Julio Cortázar", 10)
    private val casa = book("ccc", "La casa de los espíritus", "Isabel Allende", 6)

    private fun show(books: List<Book>, onBookClicked: (String) -> Unit = {}): BookListViewModel {
        val repository = FakeBookRepository(seed = books)
        val viewModel =
            BookListViewModel(GetBooksUseCase(repository), DeleteBookUseCase(repository))
        composeTestRule.setContent {
            val host = remember { TopBarSearchHost() }
            Column {
                SearchTopBar(title = "Title", spec = host.current)
                BookListRoute(
                    viewModel = viewModel,
                    searchHost = host,
                    onBookClicked = onBookClicked,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        composeTestRule.waitForIdle()
        return viewModel
    }

    private fun pressBack() {
        composeTestRule.runOnUiThread {
            composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()
    }

    private fun assertSearchClosed() {
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_CLOSE_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).assertExists()
        composeTestRule.onNodeWithText("Title").assertExists()
    }

    @Test
    fun magnifierOpens_typingNarrowsLive_andCloseRestores() {
        val viewModel = show(listOf(cien, rayuela, casa))
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithText("Title").assertDoesNotExist()

        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).performTextInput("garcia")

        composeTestRule.onNodeWithText("Cien años de soledad").assertExists()
        composeTestRule.onNodeWithText("Rayuela").assertDoesNotExist()
        composeTestRule.onNodeWithText("La casa de los espíritus").assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.COUNT)
            .assertTextEquals("1 of 3 books matching the search")

        composeTestRule.onNodeWithTag(BookListTags.SEARCH_CLOSE_BUTTON).performClick()

        assertSearchClosed()
        assertEquals(SearchUiState(), viewModel.searchState.value)
        composeTestRule.onNodeWithText("Rayuela").assertExists()
        composeTestRule.onNodeWithText("La casa de los espíritus").assertExists()
        composeTestRule.onNodeWithTag(BookListTags.COUNT).assertTextEquals("3 books")

        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(""))
        )
    }

    @Test
    fun noMatch_showsTheNoMatchesMessage() {
        show(listOf(cien, rayuela))
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).performClick()

        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).performTextInput("zzz")

        composeTestRule.onNodeWithTag(BookListTags.SEARCH_EMPTY)
            .assertTextEquals("No books match your search.")
        composeTestRule.onNodeWithText("No books yet. Add one to get started.").assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.COUNT)
            .assertTextEquals("0 of 2 books matching the search")
    }

    @Test
    fun systemBack_closesTheSearch_andDoesNotLeave() {
        val viewModel = show(listOf(cien, rayuela))
        val dispatcher = composeTestRule.activity.onBackPressedDispatcher
        assertFalse(dispatcher.hasEnabledCallbacks())
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).performTextInput("ray")
        composeTestRule.onNodeWithText("Cien años de soledad").assertDoesNotExist()
        assertTrue(dispatcher.hasEnabledCallbacks())

        pressBack()

        assertSearchClosed()
        assertEquals(SearchUiState(), viewModel.searchState.value)
        composeTestRule.onNodeWithText("Cien años de soledad").assertExists()
        composeTestRule.onNodeWithText("Rayuela").assertExists()
        assertFalse(composeTestRule.activity.isFinishing)
        assertFalse(dispatcher.hasEnabledCallbacks())
    }

    @Test
    fun openingABook_closesTheSearchBeforeNavigating_andKeepsTheFilters() {
        val searchAtClick = mutableListOf<Pair<String, SearchUiState>>()
        lateinit var viewModel: BookListViewModel
        viewModel = show(
            listOf(
                cien,
                rayuela,
                casa,
                book("dddd", "Soledad compartida", "Ana Nunez", 5),
                book("eeeee", "Dune", "Frank Herbert", null)
            ),
            onBookClicked = { id -> searchAtClick += id to viewModel.searchState.value }
        )
        composeTestRule.onNodeWithTag(BookListTags.minRating(MinRatingFilter.EIGHT_PLUS))
            .performClick()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).performTextInput("soledad")
        composeTestRule.onNodeWithText("Rayuela").assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.COUNT)
            .assertTextEquals("1 of 5 books rated 8+ matching the search")

        composeTestRule.onNodeWithText("Cien años de soledad").performClick()

        assertEquals(listOf("c" to SearchUiState()), searchAtClick)
        assertSearchClosed()
        composeTestRule.onNodeWithTag(BookListTags.minRating(MinRatingFilter.EIGHT_PLUS))
            .assertIsSelected()
        composeTestRule.onNodeWithText("Cien años de soledad").assertExists()
        composeTestRule.onNodeWithText("Rayuela").assertExists()
        composeTestRule.onNodeWithText("Soledad compartida").assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.COUNT).assertTextEquals("2 of 5 books rated 8+")
    }
}

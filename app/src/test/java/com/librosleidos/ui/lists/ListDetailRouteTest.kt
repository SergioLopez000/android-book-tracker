package com.librosleidos.ui.lists

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.LeaveOrRemoveMemberUseCase
import com.librosleidos.ui.components.SearchTopBar
import com.librosleidos.ui.components.TopBarSearchHost
import com.librosleidos.ui.list.SearchUiState
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Task 3.2.1 route level (design D6, D10): [ListDetailRoute] inside a top-bar
 * host, as `MainActivity` provides it. Spec shared-book-lists "Search a List's
 * Books" (Search narrows the list's books, No matches on the list, Opening a
 * list book closes the search, Close restores the list's books) and
 * book-search "Top-Bar Search Field" (System Back closes the search).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h2000dp")
class ListDetailRouteTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val me = Member("u1", "Reader u1")
    private val ana = Member("u2", "Ana")
    private val cien = Book(
        "c",
        "Cien años de soledad",
        "Gabriel García Márquez",
        null,
        null,
        "",
        LocalDate.of(2025, 3, 2)
    )
    private val rayuela =
        Book("r", "Rayuela", "Julio Cortázar", null, null, "", LocalDate.of(2025, 2, 1))

    private val kindred =
        Book("w1", "Kindred", "Octavia E. Butler", null, null, "", null, EntryStatus.WISHLIST)

    private fun show(
        onBookClicked: (String) -> Unit = {},
        personal: List<Book> = emptyList()
    ): ListDetailViewModel<Book> {
        val lists = FakeLists(lists = listOf(SharedList("l1", "Club")), members = listOf(me, ana))
        val viewModel = ListDetailViewModel(
            listId = "l1",
            repository = lists,
            listEntries = FakeBookRepository(seed = listOf(cien, rayuela)),
            personalEntries = FakeBookRepository(seed = personal),
            leaveOrRemove = LeaveOrRemoveMemberUseCase(lists),
            currentMember = { me }
        )
        composeTestRule.setContent {
            val host = remember { TopBarSearchHost() }
            Column {
                SearchTopBar(title = "Title", spec = host.current)
                ListDetailRoute(
                    viewModel = viewModel,
                    onAddBook = {},
                    onBookClicked = onBookClicked,
                    onLeft = {},
                    searchHost = host,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        composeTestRule.waitForIdle()
        return viewModel
    }

    private fun search(query: String) {
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_FIELD).performTextInput(query)
    }

    private fun assertSearchClosedWithEveryBook() {
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_CLOSE_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_BUTTON).assertExists()
        composeTestRule.onNodeWithText("Title").assertExists()
        composeTestRule.onNodeWithTag(ListsTags.book("c")).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.book("r")).assertExists()
    }

    @Test
    fun magnifierOpens_typingNarrowsTheListBooks_andCloseRestores() {
        val viewModel = show()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_BUTTON)
            .assertContentDescriptionEquals("Search books")

        search("garcia")

        composeTestRule.onNodeWithText("Title").assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.book("c")).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.book("r")).assertDoesNotExist()
        composeTestRule.onNodeWithText("Club").assertExists()
        composeTestRule.onNodeWithText("Ana").assertExists()
        composeTestRule.onNodeWithTag(ListsTags.ADD_BOOK_BUTTON).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.COPY_BUTTON).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.INVITE_BUTTON).assertExists()

        composeTestRule.onNodeWithTag(ListsTags.SEARCH_CLOSE_BUTTON).performClick()

        assertSearchClosedWithEveryBook()
        assertEquals(SearchUiState(), viewModel.searchState.value)
    }

    @Test
    fun noMatch_showsTheNoMatchesMessageInPlaceOfTheRows() {
        show()

        search("zzz")

        composeTestRule.onNodeWithTag(ListsTags.SEARCH_EMPTY)
            .assertTextEquals("No books match your search.")
        composeTestRule.onNodeWithTag(ListsTags.book("c")).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.book("r")).assertDoesNotExist()
        composeTestRule.onNodeWithText("Ana").assertExists()
    }

    @Test
    fun systemBack_closesTheSearch_andDoesNotLeave() {
        val viewModel = show()
        val dispatcher = composeTestRule.activity.onBackPressedDispatcher
        assertFalse(dispatcher.hasEnabledCallbacks())
        search("ray")
        composeTestRule.onNodeWithTag(ListsTags.book("c")).assertDoesNotExist()
        assertTrue(dispatcher.hasEnabledCallbacks())

        composeTestRule.runOnUiThread { dispatcher.onBackPressed() }
        composeTestRule.waitForIdle()

        assertSearchClosedWithEveryBook()
        assertEquals(SearchUiState(), viewModel.searchState.value)
        assertFalse(composeTestRule.activity.isFinishing)
        assertFalse(dispatcher.hasEnabledCallbacks())
    }

    /** want-to-read S10 ("Only wishlist entries to copy"; 2b review R2-001/R3-001). */
    @Test
    fun copyPicker_withOnlyWishlistBooks_saysThereAreNoBooksToCopy() {
        show(personal = listOf(kindred))

        composeTestRule.onNodeWithTag(ListsTags.COPY_BUTTON).performClick()

        composeTestRule.onNodeWithTag(ListsTags.COPY_DIALOG).assertExists()
        composeTestRule.onNodeWithText("You have no books to copy.").assertExists()
        composeTestRule.onNodeWithTag(ListsTags.copyItem("w1")).assertDoesNotExist()
        composeTestRule.onNodeWithText("Kindred", substring = true).assertDoesNotExist()
    }

    @Test
    fun copyPicker_offersTheReadBookAndNotTheWishlistOne() {
        show(personal = listOf(cien, kindred))

        composeTestRule.onNodeWithTag(ListsTags.COPY_BUTTON).performClick()

        composeTestRule.onNodeWithTag(ListsTags.copyItem("c")).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.copyItem("w1")).assertDoesNotExist()
        composeTestRule.onNodeWithText("You have no books to copy.").assertDoesNotExist()
    }

    @Test
    fun openingAListBook_closesTheSearchBeforeNavigating() {
        val searchAtClick = mutableListOf<Pair<String, SearchUiState>>()
        lateinit var viewModel: ListDetailViewModel<Book>
        viewModel =
            show(onBookClicked = { id -> searchAtClick += id to viewModel.searchState.value })
        search("cortazar")
        composeTestRule.onNodeWithTag(ListsTags.book("c")).assertDoesNotExist()

        composeTestRule.onNodeWithTag(ListsTags.book("r")).performClick()

        assertEquals(listOf("r" to SearchUiState()), searchAtClick)
        assertSearchClosedWithEveryBook()
    }
}

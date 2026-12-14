package com.librosleidos.ui.lists

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.model.SharedList
import com.librosleidos.ui.components.SearchTags
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ListsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val club = SharedList("l1", "Club")

    private fun lists(
        state: ListsUiState,
        onOpen: (String) -> Unit = {},
        onCreateConfirmed: (String) -> Unit = {},
        onDeleteConfirmed: () -> Unit = {}
    ) = composeTestRule.setContent {
        ListsScreen(
            state = state,
            onOpen = onOpen,
            onCreateRequested = {},
            onCreateDismissed = {},
            onCreateConfirmed = onCreateConfirmed,
            onDeleteRequested = {},
            onDeleteConfirmed = onDeleteConfirmed,
            onDeleteCancelled = {}
        )
    }

    @Test
    fun listsAreRenderedAndOpenable() {
        var opened: String? = null
        lists(ListsUiState(lists = listOf(club), isLoading = false), onOpen = { opened = it })

        composeTestRule.onNodeWithText("Club").performClick()

        assertEquals("l1", opened)
    }

    @Test
    fun noLists_showsEmptyState() {
        lists(ListsUiState(isLoading = false))

        composeTestRule.onNodeWithTag(ListsTags.EMPTY_STATE).assertExists()
    }

    private val thursday = SharedList("b1", "Thursday book club")
    private val summer = SharedList("b2", "Summer reads")
    private val friday = SharedList("m1", "Friday film club", ListKind.MOVIES)

    @Test
    fun lists_areSplitIntoBookAndMovieSections() {
        var opened: String? = null
        lists(
            ListsUiState(lists = listOf(friday, thursday, summer), isLoading = false),
            onOpen = { opened = it }
        )

        composeTestRule.onNodeWithTag(ListsTags.SECTION_BOOKS).assertTextEquals("Book lists · 2")
        composeTestRule.onNodeWithTag(ListsTags.SECTION_MOVIES).assertTextEquals("Movie lists · 1")
        composeTestRule.onNodeWithText("Thursday book club").assertExists()
        composeTestRule.onNodeWithText("Summer reads").assertExists()
        composeTestRule.onNodeWithText("Friday film club").performClick()
        assertEquals("m1", opened)
    }

    @Test
    fun anEmptyKind_showsItsOwnMessageUnderItsHeader() {
        lists(ListsUiState(lists = listOf(thursday), isLoading = false))

        composeTestRule.onNodeWithTag(ListsTags.SECTION_MOVIES).assertTextEquals("Movie lists · 0")
        composeTestRule.onNodeWithText("No movie lists yet.").assertExists()
        composeTestRule.onNodeWithText("No book lists yet.").assertDoesNotExist()
    }

    @Test
    fun onlyMovieLists_showsTheBookEmptyMessage() {
        lists(ListsUiState(lists = listOf(friday), isLoading = false))

        composeTestRule.onNodeWithTag(ListsTags.SECTION_BOOKS).assertTextEquals("Book lists · 0")
        composeTestRule.onNodeWithText("No book lists yet.").assertExists()
    }

    @Test
    fun noLists_showsTheCombinedMessage() {
        lists(ListsUiState(isLoading = false))

        composeTestRule.onNodeWithTag(ListsTags.EMPTY_STATE)
            .assertTextEquals("No lists yet. Create one to share books or movies.")
        composeTestRule.onNodeWithTag(ListsTags.SECTION_BOOKS).assertDoesNotExist()
    }

    @Test
    fun createDialog_showsTheKindRadiosWithTheSelectedOne() {
        lists(
            ListsUiState(
                isLoading = false,
                showCreateDialog = true,
                createKind = ListKind.MOVIES
            )
        )

        composeTestRule.onNodeWithText("List of").assertExists()
        composeTestRule.onNodeWithText("The type cannot change later.").assertExists()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_KIND_MOVIES).assertIsSelected()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_KIND_BOOKS).assertIsNotSelected()
    }

    @Test
    fun createDialog_reportsTheChosenKind() {
        var chosen: ListKind? = null
        composeTestRule.setContent {
            ListsScreen(
                state = ListsUiState(isLoading = false, showCreateDialog = true),
                onOpen = {},
                onCreateRequested = {},
                onCreateDismissed = {},
                onCreateConfirmed = {},
                onDeleteRequested = {},
                onDeleteConfirmed = {},
                onDeleteCancelled = {},
                onCreateKindSelected = { chosen = it }
            )
        }

        composeTestRule.onNodeWithTag(ListsTags.CREATE_KIND_MOVIES).performClick()

        assertEquals(ListKind.MOVIES, chosen)
    }

    @Test
    fun createDialog_submitsTheTypedName() {
        var name: String? = null
        lists(ListsUiState(isLoading = false, showCreateDialog = true), onCreateConfirmed = {
            name =
                it
        })

        composeTestRule.onNodeWithTag(ListsTags.CREATE_NAME_FIELD).performTextInput("Friends")
        composeTestRule.onNodeWithTag(ListsTags.CREATE_CONFIRM_BUTTON).performClick()

        assertEquals("Friends", name)
    }

    @Test
    fun deleteConfirmation_namesTheListAndConfirms() {
        var confirmed = false
        lists(
            ListsUiState(lists = listOf(club), isLoading = false, pendingDeleteId = "l1"),
            onDeleteConfirmed = { confirmed = true }
        )

        composeTestRule.onNodeWithTag(ListsTags.DELETE_DIALOG).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.DELETE_CONFIRM_BUTTON).performClick()

        assertTrue(confirmed)
    }

    @Test
    fun message_isShown() {
        lists(ListsUiState(isLoading = false, message = ListsMessages.NEEDS_CONNECTION))

        composeTestRule.onNodeWithText(ListsMessages.NEEDS_CONNECTION).assertExists()
    }

    @Test
    fun detail_showsMembersBooksAndRemovesAMember() {
        val ana = Member("u2", "Ana")
        val dune =
            Book("b1", "Dune", "Frank Herbert", null, Rating(9), "", LocalDate.of(2026, 1, 15))
        var removed: String? = null
        composeTestRule.setContent {
            ListDetailScreen(
                state = ListDetailUiState<Book>(
                    name = "Club",
                    members = listOf(ana),
                    entries = listOf(dune),
                    selfUid = "u1"
                ),
                onAddBook = {},
                onBookClicked = {},
                onRemoveMember = { removed = it },
                onCopyRequested = {},
                onCopyDismissed = {},
                onCopyBook = {}
            )
        }

        composeTestRule.onNodeWithText("Club").assertExists()
        composeTestRule.onNodeWithText("Dune").assertExists()
        composeTestRule.onNodeWithTag(ListsTags.removeMember("u2")).performClick()

        assertEquals("u2", removed)
    }

    @Test
    fun detail_rowsShowTheSameRatingBadgeAsTheBookList() {
        val rated =
            Book("b1", "Dune", "Frank Herbert", null, Rating(6), "", LocalDate.of(2026, 1, 15))
        val unrated = rated.copy(id = "b2", title = "Emma", rating = null)
        composeTestRule.setContent {
            ListDetailScreen(
                state = ListDetailUiState<Book>(name = "Club", entries = listOf(rated, unrated)),
                onAddBook = {},
                onBookClicked = {},
                onRemoveMember = {},
                onCopyRequested = {},
                onCopyDismissed = {},
                onCopyBook = {}
            )
        }

        composeTestRule.onNodeWithTag("list_detail_book_rating_b1", useUnmergedTree = true)
            .assertContentDescriptionEquals("Rating 6 of 10")
        composeTestRule.onNodeWithTag("list_detail_book_rating_b2", useUnmergedTree = true)
            .assertContentDescriptionEquals("Not rated")
        assertEquals("list_detail_book_rating_x", ListsTags.bookRating("x"))
    }

    private fun detail(state: ListDetailUiState<Book>) = composeTestRule.setContent {
        ListDetailScreen(
            state = state,
            onAddBook = {},
            onBookClicked = {},
            onRemoveMember = {},
            onCopyRequested = {},
            onCopyDismissed = {},
            onCopyBook = {}
        )
    }

    /** Task 3.2.1. Spec shared-book-lists "Search a List's Books" (No matches on the list). */
    @Test
    fun detail_searchWithNoMatches_showsTheMessageAndKeepsMembersAndActions() {
        detail(
            ListDetailUiState<Book>(
                name = "Club",
                members = listOf(Member("u2", "Ana")),
                isSearchActive = true
            )
        )

        composeTestRule.onNodeWithTag(ListsTags.SEARCH_EMPTY)
            .assertTextEquals("No books match your search.")
        composeTestRule.onNodeWithText("Club").assertExists()
        composeTestRule.onNodeWithText("Ana").assertExists()
        composeTestRule.onNodeWithTag(ListsTags.ADD_BOOK_BUTTON).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.COPY_BUTTON).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.INVITE_BUTTON).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.MESSAGE).assertDoesNotExist()
    }

    /** PRESERVE: an empty list without a search shows no no-matches message. */
    @Test
    fun detail_noBooksWithoutASearch_showsNoMessage() {
        detail(ListDetailUiState<Book>(name = "Club"))

        composeTestRule.onNodeWithTag(ListsTags.SEARCH_EMPTY).assertDoesNotExist()
        composeTestRule.onNodeWithText("No books match your search.").assertDoesNotExist()
    }

    /** Spec book-search "No-Matches Message": only an empty result shows it. */
    @Test
    fun detail_searchWithMatches_showsTheRowsAndNoMessage() {
        val dune =
            Book("b1", "Dune", "Frank Herbert", null, Rating(9), "", LocalDate.of(2026, 1, 15))
        detail(
            ListDetailUiState<Book>(name = "Club", entries = listOf(dune), isSearchActive = true)
        )

        composeTestRule.onNodeWithTag(ListsTags.book("b1")).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_EMPTY).assertDoesNotExist()
    }

    /** Design D11: stable list-detail search tags, mirrored in e2e. */
    @Test
    fun searchTags_followTheListDetailNaming() {
        assertEquals("list_detail_search_button", ListsTags.SEARCH_BUTTON)
        assertEquals("list_detail_search_field", ListsTags.SEARCH_FIELD)
        assertEquals("list_detail_search_close_button", ListsTags.SEARCH_CLOSE_BUTTON)
        assertEquals("list_detail_search_empty", ListsTags.SEARCH_EMPTY)
        assertEquals(
            SearchTags(
                button = "list_detail_search_button",
                field = "list_detail_search_field",
                closeButton = "list_detail_search_close_button"
            ),
            ListsTags.SEARCH
        )
    }

    @Test
    fun detail_copyPickerCopiesAPersonalBook() {
        val dune =
            Book("b1", "Dune", "Frank Herbert", null, Rating(9), "", LocalDate.of(2026, 1, 15))
        var copied: String? = null
        composeTestRule.setContent {
            ListDetailScreen(
                state = ListDetailUiState<Book>(
                    name = "Club",
                    showCopyPicker = true,
                    personalEntries = listOf(dune)
                ),
                onAddBook = {},
                onBookClicked = {},
                onRemoveMember = {},
                onCopyRequested = {},
                onCopyDismissed = {},
                onCopyBook = { copied = it }
            )
        }

        composeTestRule.onNodeWithTag(ListsTags.copyItem("b1")).performClick()

        assertEquals("b1", copied)
    }
}

package com.librosleidos

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.ui.edit.BookEditTags
import com.librosleidos.ui.lists.ListsTags
import com.librosleidos.ui.movieedit.MovieEditTags
import com.librosleidos.ui.navigation.Section
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec shared-book-lists "Movie List Detail", "Movies Are Copies"; design D15 kind resolution. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = SmokeTestApp::class)
class MovieListDetailSmokeTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<SmokeTestApp>()

    private fun waitForText(text: String) = composeTestRule.waitUntil(timeoutMillis = 5_000) {
        composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun openLists() {
        composeTestRule.onNodeWithTag(Section.LISTS.tag).performClick()
        composeTestRule.waitForIdle()
    }

    private fun createList(kindTag: String, name: String) {
        composeTestRule.onNodeWithTag(ListsTags.CREATE_BUTTON).performClick()
        composeTestRule.onNodeWithTag(kindTag).performClick()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_NAME_FIELD).performTextInput(name)
        composeTestRule.onNodeWithTag(ListsTags.CREATE_CONFIRM_BUTTON).performClick()
        waitForText(name)
    }

    @Test
    fun openingAMovieList_addMovieSavesIntoTheListNotThePersonalMovies() {
        openLists()
        createList(ListsTags.CREATE_KIND_MOVIES, "Films")
        composeTestRule.onNodeWithText("Films").performClick()
        waitForText("Add movie")

        composeTestRule.onNodeWithText("Copy from my movies").assertExists()
        composeTestRule.onNodeWithText("Add book").assertDoesNotExist()
        // The section bar is hidden on the list detail and on the list movie edit.
        composeTestRule.onNodeWithTag(Section.LISTS.tag).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.ADD_MOVIE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Add movie").assertExists()
        composeTestRule.onNodeWithTag(Section.LISTS.tag).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.TITLE_FIELD).performTextInput("Perfect Days")
        composeTestRule.onNodeWithTag(MovieEditTags.SAVE_BUTTON).performScrollTo().performClick()
        // The title also sits in the form's field, so wait for the detail's own row (it shows "Copy from my movies").
        waitForText("Copy from my movies")
        composeTestRule.waitForIdle()

        val listId = runBlocking { app.lists.observeLists().first().single().id }
        val inList = runBlocking {
            app.lists.moviesOf(listId).observe(BookSort.DATE_FINISHED_DESC, null, null).first()
        }
        val personal = runBlocking {
            app.movies.observe(BookSort.DATE_FINISHED_DESC, null, null).first()
        }
        assertEquals(listOf("Perfect Days"), inList.map { it.title })
        assertEquals(emptyList<String>(), personal.map { it.title })
    }

    @Test
    fun aBookListDetailIsUnchanged() {
        openLists()
        createList(ListsTags.CREATE_KIND_BOOKS, "Club")
        composeTestRule.onNodeWithText("Club").performClick()
        waitForText("Add book")

        composeTestRule.onNodeWithText("Copy from my books").assertExists()
        composeTestRule.onNodeWithText("Add movie").assertDoesNotExist()
    }

    private fun waitForTag(tag: String) = composeTestRule.waitUntil(timeoutMillis = 5_000) {
        composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private val readBook = Book(
        id = "d",
        title = "Dune",
        author = "Frank Herbert",
        coverUrl = null,
        rating = null,
        review = "",
        dateFinished = LocalDate.of(2025, 1, 15)
    )
    private val wantedBook = Book(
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

    /** want-to-read task 9.2 (design D15). Spec shared-book-lists "Only Finished Entries in Lists". */
    @Test
    fun aBookListAddForm_hasNoStatusChoice_andSavesAReadCopy() {
        openLists()
        createList(ListsTags.CREATE_KIND_BOOKS, "Club")
        composeTestRule.onNodeWithText("Club").performClick()
        waitForText("Copy from my books")
        composeTestRule.onNodeWithTag(ListsTags.ADD_BOOK_BUTTON).performClick()
        waitForTag(BookEditTags.TITLE_FIELD)

        composeTestRule.onNodeWithTag(BookEditTags.STATUS_FINISHED).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookEditTags.STATUS_WISHLIST).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookEditTags.TITLE_FIELD).performTextInput("Kindred")
        composeTestRule.onNodeWithTag(BookEditTags.SAVE_BUTTON).performScrollTo().performClick()
        waitForText("Copy from my books")
        composeTestRule.waitForIdle()

        val listId = runBlocking { app.lists.observeLists().first().single().id }
        val inList = runBlocking {
            app.lists.booksOf(listId).observe(BookSort.DATE_FINISHED_DESC, null, null).first()
        }
        assertEquals(
            listOf("Kindred" to EntryStatus.FINISHED),
            inList.map {
                it.title to it.status
            }
        )
    }

    /** want-to-read task 9.2: editing a list movie shows no status choice. */
    @Test
    fun aListMovieEdit_hasNoStatusChoice() {
        openLists()
        createList(ListsTags.CREATE_KIND_MOVIES, "Films")
        val listId = runBlocking { app.lists.observeLists().first().single().id }
        runBlocking {
            app.lists.moviesOf(listId).save(
                Movie("m1", "Past Lives", "", null, null, "", LocalDate.of(2025, 2, 22))
            )
        }
        composeTestRule.onNodeWithText("Films").performClick()
        waitForText("Past Lives")
        composeTestRule.onNodeWithText("Past Lives").performClick()
        waitForTag(MovieEditTags.TITLE_FIELD)

        composeTestRule.onNodeWithText("Edit movie").assertExists()
        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_FINISHED).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_WISHLIST).assertDoesNotExist()
    }

    /** want-to-read task 9.2 (design D15). Spec shared-book-lists "Only Finished Entries in Lists". */
    @Test
    fun theCopyPickerNeverListsAWantToReadBook() {
        runBlocking {
            app.books.save(readBook)
            app.books.save(wantedBook)
        }
        openLists()
        createList(ListsTags.CREATE_KIND_BOOKS, "Club")
        composeTestRule.onNodeWithText("Club").performClick()
        waitForText("Copy from my books")
        composeTestRule.onNodeWithTag(ListsTags.COPY_BUTTON).performClick()
        waitForTag(ListsTags.COPY_DIALOG)

        composeTestRule.onNodeWithTag(ListsTags.copyItem("d")).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.copyItem("k")).assertDoesNotExist()
    }
}

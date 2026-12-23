package com.librosleidos

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.ui.account.DeleteAccountMessages
import com.librosleidos.ui.account.DeleteAccountTags
import com.librosleidos.ui.auth.SignInTags
import com.librosleidos.ui.edit.BookEditTags
import com.librosleidos.ui.list.BookListTags
import com.librosleidos.ui.lists.ListsTags
import com.librosleidos.ui.movieedit.MovieEditTags
import com.librosleidos.ui.movies.MovieListTags
import com.librosleidos.ui.navigation.Section
import com.librosleidos.ui.stats.StatsTags
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Task 7.3 (design: "Wiring & Integration") — runtime-harness smoke test
 * proving the full dependency graph assembles without crashing. Launching
 * [MainActivity] exercises [com.librosleidos.di.AppContainer] construction
 * end to end (in-memory book store,
 * [com.librosleidos.data.remote.HttpUrlConnectionClient],
 * [com.librosleidos.data.remote.ChainedMetadataSource], all 5 use cases,
 * both `ViewModelProvider.Factory`s) — if `AppContainer` threw on
 * construction, `onCreate` would crash and this test would fail immediately
 * rather than time out. It then renders the list screen's empty-state
 * message on a fresh, empty store (task 7.3: "app launches to list
 * screen, empty-state shown on fresh DB").
 *
 * The app class is [SmokeTestApp] (design D9): auth is a fake in-memory
 * gateway that starts signed in, so the gate lets the list screen through
 * without Firebase; the book store is in memory.
 *
 * [androidx.compose.ui.test.junit4.createAndroidComposeRule] launches
 * [MainActivity] via a real Robolectric activity lifecycle (same harness
 * proven since Task 0's spike). [waitUntil] gives the first emission
 * of the book flow time to reach the screen before asserting.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = SmokeTestApp::class)
class MainActivitySmokeTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    @Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w411dp-h891dp")
    fun appLaunches_assemblesDependencyGraphAndShowsEmptyState() {
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithText("No books yet. Add one to get started.")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeTestRule.onNodeWithText("No books yet. Add one to get started.").assertExists()
    }

    /**
     * Task 2.1.2 (design D5). Spec: book-search "Top-Bar Search Field" (Open the
     * search, Other screens unchanged). My books shows the app title and the
     * magnifier; the edit screen and the shared lists screen show the title
     * only; coming back to My books brings the magnifier back, so the leaving
     * screen did not clear it.
     */
    @Test
    fun topBar_showsTheMagnifierOnMyBooksOnly() {
        val appTitle = composeTestRule.activity.getString(R.string.app_name)
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag(BookListTags.SEARCH_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("My books").assertExists()
        composeTestRule.onNodeWithContentDescription("Search books").assertExists()

        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(appTitle).assertExists()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()

        composeTestRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Search books").assertExists()

        composeTestRule.onNodeWithTag(Section.LISTS.tag).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Shared lists").assertExists()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()
    }

    /**
     * Spec: book-search "Top-Bar Search Field" (Open the search, System Back
     * closes the search) through the real activity bar.
     */
    @Test
    @Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w411dp-h891dp")
    fun myBooks_magnifierOpensTheField_andBackClosesItWithoutLeaving() {
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag(BookListTags.SEARCH_BUTTON)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).performTextInput("zzz")
        composeTestRule.onNodeWithText("No books match your search.").assertExists()

        composeTestRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(BookListTags.SEARCH_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).assertExists()
        composeTestRule.onNodeWithText("No books yet. Add one to get started.").assertExists()
        assert(!composeTestRule.activity.isFinishing) { "Back must not leave the screen" }
    }

    /**
     * Task 3.2.1 (design D5, D10). Spec shared-book-lists "Search a List's Books" and book-search
     * "Top-Bar Search Field" (Other screens unchanged, System Back closes the search): among the lists
     * screens only the list detail shows the magnifier; Back closes its search without leaving, and the
     * lists overview and My books keep their own bars.
     */
    @Test
    fun topBar_showsTheListSearchOnTheListDetailOnly() {
        val dispatcher = composeTestRule.activity.onBackPressedDispatcher
        fun back() {
            composeTestRule.activityRule.scenario.onActivity { dispatcher.onBackPressed() }
            composeTestRule.waitForIdle()
        }
        composeTestRule.onNodeWithTag(Section.LISTS.tag).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_BUTTON).performClick()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_NAME_FIELD).performTextInput("Club")
        composeTestRule.onNodeWithTag(ListsTags.CREATE_CONFIRM_BUTTON).performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("Club").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Club").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ListsTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_FIELD).performTextInput("zzz")
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_EMPTY).assertExists()
        back()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_BUTTON).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.ADD_BOOK_BUTTON).assertExists()

        back()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_BUTTON).assertExists()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()
        back()
        composeTestRule.onNodeWithTag(BookListTags.SEARCH_BUTTON).assertExists()
        composeTestRule.onNodeWithTag(ListsTags.SEARCH_BUTTON).assertDoesNotExist()
    }

    @Test
    fun deletingTheAccountFromTheEntryPointReturnsToSignIn() {
        composeTestRule.onNodeWithTag(DeleteAccountTags.ENTRY_BUTTON).performClick()
        composeTestRule.onNodeWithTag(DeleteAccountTags.CONFIRMATION_FIELD)
            .performTextInput(DeleteAccountMessages.CONFIRM_WORD)
        composeTestRule.onNodeWithTag(DeleteAccountTags.CONFIRM_BUTTON).performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag(SignInTags.SCREEN).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun back() {
        composeTestRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()
    }

    private fun open(section: Section) {
        composeTestRule.onNodeWithTag(section.tag).performClick()
        composeTestRule.waitForIdle()
    }

    private fun hasTestTagPrefix(prefix: String) = SemanticsMatcher("tag starts with $prefix") {
        it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true
    }

    private fun waitForTag(tag: String) = composeTestRule.waitUntil(timeoutMillis = 5_000) {
        composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitForText(text: String) = composeTestRule.waitUntil(timeoutMillis = 5_000) {
        composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    /** Spec section-navigation "Starts on Books", "No shared-lists button", "Section Titles". */
    @Test
    fun startsOnMyBooksWithBooksSelectedAndNoSharedListsButton() {
        waitForText("My books")
        composeTestRule.onNodeWithTag(Section.BOOKS.tag).assertIsSelected()
        composeTestRule.onNodeWithTag(Section.MOVIES.tag).assertIsNotSelected()
        composeTestRule.onNodeWithText("Shared lists").assertDoesNotExist()
    }

    /** Spec "Switch to Movies", "Switch to Lists", "Back from Movies", "Titles follow the section". */
    @Test
    @Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w411dp-h891dp")
    fun sectionsShowTheirTitleAndContent_andBackReturnsToBooks() {
        open(Section.MOVIES)
        composeTestRule.onNodeWithText("My movies").assertExists()
        composeTestRule.onNodeWithTag(Section.MOVIES.tag).assertIsSelected()
        composeTestRule.onNodeWithContentDescription("Search movies").assertExists()
        waitForText("No movies yet. Add one to get started.")
        back()
        composeTestRule.onNodeWithText("My books").assertExists()
        composeTestRule.onNodeWithTag(Section.BOOKS.tag).assertIsSelected()

        open(Section.LISTS)
        composeTestRule.onNodeWithText("Shared lists").assertExists()
        composeTestRule.onNodeWithTag(Section.LISTS.tag).assertIsSelected()
        back()
        composeTestRule.onNodeWithText("My books").assertExists()
    }

    /** Spec "Filters kept across a switch", "Sections are independent", "Search kept across a switch". */
    @Test
    fun eachSectionKeepsItsOwnFiltersAndSearch() {
        // The fixed book tabs (want-to-read D10) push the chip below the default screen's fold.
        composeTestRule.onNodeWithTag(BookListTags.minRating(MinRatingFilter.EIGHT_PLUS))
            .performScrollTo()
            .performClick()
        open(Section.MOVIES)
        composeTestRule.onNodeWithTag(MovieListTags.LIBRARY.minRating(MinRatingFilter.ALL))
            .assertIsSelected()
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_BUTTON).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_FIELD).performTextInput("dune")
        open(Section.LISTS)
        open(Section.MOVIES)
        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_FIELD).assertTextContains("dune")
        open(Section.BOOKS)
        composeTestRule.onNodeWithTag(BookListTags.minRating(MinRatingFilter.EIGHT_PLUS))
            .assertIsSelected()
    }

    /**
     * want-to-read task 6.2 TRIANGULATE: the movie tab lives in the Movies entry's ViewModel,
     * which the section switch saves and restores. Spec movie-library "Movie Library Tabs"
     * (Tab kept after switching sections).
     */
    @Test
    fun movieWantToWatchTab_isKeptAfterSwitchingToBooksAndBack() {
        val emptyWishlist = "Nothing in Want to watch yet. Add a movie you plan to watch."
        open(Section.MOVIES)
        waitForTag(MovieListTags.TAB_WISHLIST)
        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).assertIsSelected()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).performClick()
        waitForText(emptyWishlist)

        open(Section.BOOKS)
        composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED).assertIsSelected()
        open(Section.MOVIES)

        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).assertIsSelected()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).assertIsNotSelected()
        composeTestRule.onNodeWithText(emptyWishlist).assertExists()
    }

    /** Spec "Hidden on other screens", movie-entry add and edit titles, Movies apart from Books. */
    @Test
    @Config(sdk = [34], qualifiers = "w411dp-h2000dp") // a tall screen: the row must be on screen
    fun movieAddAndEdit_hideTheBar_andStayInMovies() {
        open(Section.MOVIES)
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(Section.MOVIES.tag).assertDoesNotExist()
        composeTestRule.onNodeWithText("Add movie").assertExists()
        composeTestRule.onNodeWithTag(MovieEditTags.TITLE_FIELD).performTextInput("Dune")
        composeTestRule.onNodeWithTag(MovieEditTags.SAVE_BUTTON).performScrollTo().performClick()
        waitForTag(Section.MOVIES.tag)
        waitForText("Dune")
        composeTestRule.onNodeWithTag(Section.MOVIES.tag).assertIsSelected()

        // The row's centre can fall on its Remove button, so tap near the top-left corner.
        composeTestRule.onNode(hasTestTagPrefix("movie_list_item_"))
            .performTouchInput { click(Offset(20f, 20f)) }
        composeTestRule.waitForIdle()
        waitForTag(MovieEditTags.TITLE_FIELD)
        waitForText("Edit movie")
        composeTestRule.onNodeWithTag(
            MovieEditTags.TITLE_FIELD
        ).performTextReplacement("Dune Part Two")
        composeTestRule.onNodeWithTag(MovieEditTags.SAVE_BUTTON).performScrollTo().performClick()
        waitForTag(Section.MOVIES.tag)
        waitForText("Dune Part Two")

        open(Section.BOOKS)
        composeTestRule.onNodeWithText("Dune Part Two").assertDoesNotExist()
    }

    /** Spec "Hidden on other screens": the bar is not shown on a list detail. */
    @Test
    fun theBarIsHiddenOnAListDetail() {
        open(Section.LISTS)
        composeTestRule.onNodeWithTag(ListsTags.CREATE_BUTTON).performClick()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_NAME_FIELD).performTextInput("Club")
        composeTestRule.onNodeWithTag(ListsTags.CREATE_CONFIRM_BUTTON).performClick()
        waitForText("Club")
        composeTestRule.onNodeWithText("Club").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(Section.LISTS.tag).assertDoesNotExist()
    }

    /** Spec shared-book-lists "Create List": the dialog preselects the last library section. */
    @Test
    fun createListPreselectsTheKindOfTheLastSection() {
        open(Section.MOVIES)
        open(Section.LISTS)
        composeTestRule.onNodeWithTag(ListsTags.CREATE_BUTTON).performClick()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_KIND_MOVIES).assertIsSelected()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_KIND_BOOKS).assertIsNotSelected()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_CANCEL_BUTTON).performClick()

        open(Section.BOOKS)
        open(Section.LISTS)
        composeTestRule.onNodeWithTag(ListsTags.CREATE_BUTTON).performClick()
        composeTestRule.onNodeWithTag(ListsTags.CREATE_KIND_BOOKS).assertIsSelected()
    }

    /** S8: on a 320x640 phone with the bottom bar the first row is on screen. */
    @Test
    @Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w320dp-h640dp")
    fun theFirstMovieRowIsVisibleOnASmallPhoneWithTheBottomBar() {
        runBlocking {
            app.movies.save(
                Movie("m1", "Past Lives", "", null, null, "", LocalDate.of(2025, 2, 22))
            )
        }
        open(Section.MOVIES)
        waitForTag(MovieListTags.item("m1"))

        composeTestRule.onNodeWithTag(Section.MOVIES.tag).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MovieListTags.item("m1")).assertIsDisplayed()
    }

    private val app get() = ApplicationProvider.getApplicationContext<SmokeTestApp>()

    private fun topOf(text: String): Float =
        composeTestRule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun saveBookForm() {
        composeTestRule.onNodeWithTag(BookEditTags.SAVE_BUTTON).performScrollTo().performClick()
        waitForTag(BookListTags.ADD_BUTTON)
        composeTestRule.waitForIdle()
    }

    private fun saveMovieForm() {
        composeTestRule.onNodeWithTag(MovieEditTags.SAVE_BUTTON).performScrollTo().performClick()
        waitForTag(MovieListTags.ADD_BUTTON)
        composeTestRule.waitForIdle()
    }

    /** From the Want to read tab: the form opens with "Want to read" selected and no date. */
    private fun addWantToReadBook(title: String) {
        composeTestRule.onNodeWithTag(BookListTags.ADD_BUTTON).performClick()
        waitForTag(BookEditTags.STATUS_WISHLIST)
        composeTestRule.onNodeWithTag(BookEditTags.STATUS_WISHLIST).assertIsSelected()
        composeTestRule.onNodeWithTag(BookEditTags.STATUS_FINISHED).assertIsNotSelected()
        composeTestRule.onNodeWithTag(BookEditTags.DATE_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookEditTags.TITLE_FIELD).performTextInput(title)
        saveBookForm()
        waitForText(title)
    }

    /**
     * want-to-read task 9.1 (design D6, D12). Spec book-entry "Add Book Manually", book-library
     * "Want to Read Tab" (oldest added first; a book moved back goes to the end of the queue).
     */
    @Test
    @Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w411dp-h2000dp")
    fun wantToReadAdd_queuesBooksOldestFirst_andABookMovedBackGoesLast() {
        runBlocking {
            app.books.save(
                Book(
                    id = "d",
                    title = "Dune",
                    author = "Frank Herbert",
                    coverUrl = null,
                    rating = Rating(9),
                    review = "",
                    dateFinished = LocalDate.of(2025, 1, 15)
                )
            )
        }
        waitForTag(BookListTags.item("d"))
        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).performClick()

        addWantToReadBook("Zebra")
        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).assertIsSelected()
        addWantToReadBook("Alpha")
        assert(topOf("Zebra") < topOf("Alpha")) { "the second book must be listed below the first" }

        composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED).performClick()
        waitForText("Dune")
        composeTestRule.onNodeWithText("Zebra").assertDoesNotExist()
        composeTestRule.onNodeWithText("Alpha").assertDoesNotExist()
        composeTestRule.onNodeWithTag(BookListTags.item("d"))
            .performTouchInput { click(Offset(20f, 20f)) }
        waitForTag(BookEditTags.STATUS_WISHLIST)
        composeTestRule.onNodeWithTag(BookEditTags.STATUS_FINISHED).assertIsSelected()
        composeTestRule.onNodeWithTag(BookEditTags.STATUS_WISHLIST).performClick()
        composeTestRule.onNodeWithTag(BookEditTags.STATUS_WARNING).assertExists()
        saveBookForm()

        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).performClick()
        waitForText("Dune")
        assert(topOf("Alpha") < topOf("Dune")) { "a book moved back must be listed last" }
        val stored = runBlocking { app.books.findById("d") }
        assertEquals(EntryStatus.WISHLIST, stored?.status)
        assertEquals(null, stored?.rating)
    }

    /**
     * want-to-read task 9.1 (design D12, D14). Spec book-entry "Mark a Book as Read",
     * library-statistics: the book counts only once it is read.
     */
    @Test
    @Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w411dp-h2000dp")
    fun markAsRead_opensTheFormAsReadWithToday_andMovesTheBookToRead() {
        val today = LocalDate.now(app.fixedClock)
        runBlocking {
            app.books.save(
                Book(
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
            )
        }
        waitForTag(BookListTags.STATS_BUTTON)
        composeTestRule.onNodeWithTag(BookListTags.STATS_BUTTON).performClick()
        waitForTag(StatsTags.BOOKS.emptyState)
        back()

        composeTestRule.onNodeWithTag(BookListTags.TAB_WISHLIST).performClick()
        waitForTag(BookListTags.markFinishedButton("k"))
        composeTestRule.onNodeWithTag(BookListTags.markFinishedButton("k")).performClick()
        waitForTag(BookEditTags.STATUS_FINISHED)
        composeTestRule.onNodeWithTag(BookEditTags.STATUS_FINISHED).assertIsSelected()
        composeTestRule.onNodeWithTag(BookEditTags.DATE_FIELD).assertTextContains(today.toString())
        saveBookForm()

        waitForText("Nothing in Want to read yet. Add a book you plan to read.")
        composeTestRule.onNodeWithTag(BookListTags.TAB_FINISHED).performClick()
        waitForTag(BookListTags.item("k"))
        val stored = runBlocking { app.books.findById("k") }
        assertEquals(EntryStatus.FINISHED, stored?.status)
        assertEquals(today, stored?.dateFinished)
        composeTestRule.onNodeWithTag(BookListTags.STATS_BUTTON).performClick()
        waitForCount(StatsTags.BOOKS.count(today.year))
        composeTestRule.onNodeWithTag(StatsTags.BOOKS.count(today.year), useUnmergedTree = true)
            .assertTextContains("1")
    }

    /**
     * want-to-read task 9.1 and 9.3 (design D12). Spec movie-entry "Add Movie Manually",
     * "Mark a Movie as Watched" (title "Edit movie"), library-statistics.
     */
    @Test
    @Config(sdk = [34], application = SmokeTestApp::class, qualifiers = "w411dp-h2000dp")
    fun wantToWatchAdd_andMarkAsWatched_moveTheMovieToWatched() {
        val today = LocalDate.now(app.fixedClock)
        open(Section.MOVIES)
        waitForTag(MovieListTags.TAB_WISHLIST)
        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).performClick()
        waitForTag(MovieEditTags.STATUS_WISHLIST)
        composeTestRule.onNodeWithText("Add movie").assertExists()
        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_WISHLIST).assertIsSelected()
        composeTestRule.onNodeWithTag(MovieEditTags.DATE_FIELD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieEditTags.TITLE_FIELD).performTextInput("Perfect Days")
        saveMovieForm()
        waitForText("Perfect Days")
        val id = runBlocking {
            app.movies.observe(BookSort.DATE_FINISHED_DESC, null, null, EntryStatus.WISHLIST)
                .first().single().id
        }
        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).performClick()
        waitForText("No movies yet. Add one to get started.")
        composeTestRule.onNodeWithTag(MovieListTags.STATS_BUTTON).performClick()
        waitForTag(StatsTags.MOVIES.emptyState)
        back()

        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).performClick()
        waitForTag(MovieListTags.markFinishedButton(id))
        composeTestRule.onNodeWithTag(MovieListTags.markFinishedButton(id)).performClick()
        waitForTag(MovieEditTags.STATUS_FINISHED)
        composeTestRule.onNodeWithText("Edit movie").assertExists()
        composeTestRule.onNodeWithTag(MovieEditTags.STATUS_FINISHED).assertIsSelected()
        composeTestRule.onNodeWithTag(MovieEditTags.DATE_FIELD).assertTextContains(today.toString())
        saveMovieForm()

        waitForText("Nothing in Want to watch yet. Add a movie you plan to watch.")
        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).performClick()
        waitForTag(MovieListTags.item(id))
        val stored = runBlocking { app.movies.findById(id) }
        assertEquals(EntryStatus.FINISHED, stored?.status)
        assertEquals(today, stored?.dateWatched)
        composeTestRule.onNodeWithTag(MovieListTags.STATS_BUTTON).performClick()
        waitForCount(StatsTags.MOVIES.count(today.year))
        composeTestRule.onNodeWithTag(StatsTags.MOVIES.count(today.year), useUnmergedTree = true)
            .assertTextContains("1")
    }

    private fun waitForCount(tag: String) = composeTestRule.waitUntil(timeoutMillis = 5_000) {
        composeTestRule.onAllNodesWithTag(tag, useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()
    }
}

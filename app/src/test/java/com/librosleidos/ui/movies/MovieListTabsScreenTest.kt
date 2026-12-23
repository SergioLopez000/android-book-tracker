package com.librosleidos.ui.movies

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.DateRangeFilter
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.MinRatingFilter
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.Rating
import com.librosleidos.ui.CoilTestRule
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
 * want-to-read task 6.1 (design D10, D13) on the stateless [MovieListScreen],
 * the movie twin of `BookListTabsScreenTest`. Spec: movie-library "Movie
 * Library Tabs", "Want to Watch Tab", "Search Movies Within the Current Tab",
 * "Movie Tab Tags", "List Movies". S7, S9, S14.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MovieListTabsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val coilTestRule = CoilTestRule()

    private val pastLives = Movie(
        id = "m1",
        title = "Past Lives",
        director = "Celine Song",
        year = 2023,
        rating = Rating(8),
        review = "Quiet and precise.",
        dateWatched = LocalDate.of(2025, 2, 22)
    )

    private fun wish(id: String, title: String, director: String = "Wim Wenders") = Movie(
        id = id,
        title = title,
        director = director,
        year = 2023,
        rating = null,
        review = "",
        dateWatched = null,
        status = EntryStatus.WISHLIST,
        addedAt = Instant.parse("2026-01-05T10:00:00Z")
    )

    private val perfectDays = wish("w1", "Perfect Days")

    private val wishlistEmptyText = "Nothing in Want to watch yet. Add a movie you plan to watch."

    private val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun setList(
        state: MovieListUiState,
        onTabSelected: (EntryStatus) -> Unit = {},
        onMarkFinished: (String) -> Unit = {},
        onDeleteRequested: (String) -> Unit = {},
        onMovieClicked: (String) -> Unit = {}
    ) {
        composeTestRule.setContent {
            MovieListScreen(
                state = state,
                onSortSelected = {},
                onMinRatingSelected = {},
                onDeleteRequested = onDeleteRequested,
                onDeleteConfirmed = {},
                onDeleteCancelled = {},
                onMovieClicked = onMovieClicked,
                onTabSelected = onTabSelected,
                onMarkFinished = onMarkFinished
            )
        }
    }

    private fun wishlistState(movies: List<Movie>, total: Int = movies.size) = MovieListUiState(
        movies = movies,
        totalCount = total,
        isLoading = false,
        isEmpty = movies.isEmpty(),
        status = EntryStatus.WISHLIST
    )

    @Test
    fun tabs_watchedThenWantToWatch_withTabRoleAndWatchedSelectedByDefault() {
        setList(MovieListUiState(movies = listOf(pastLives), totalCount = 1, isLoading = false))

        val watched = composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED)
        val wishlist = composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST)
        watched.assertTextEquals("Watched").assert(isTab).assertIsSelected()
        wishlist.assertTextEquals("Want to watch").assert(isTab).assertIsNotSelected()
        assertTrue(
            watched.getUnclippedBoundsInRoot().left < wishlist.getUnclippedBoundsInRoot().left
        )
    }

    @Test
    fun tabs_wishlistSelected_isAnnounced_andClicksReportTheStatus() {
        val selected = mutableListOf<EntryStatus>()
        setList(wishlistState(listOf(perfectDays)), onTabSelected = { selected += it })

        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).assertIsSelected()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_FINISHED).assertIsNotSelected()
            .performClick()
        composeTestRule.onNodeWithTag(MovieListTags.TAB_WISHLIST).performClick()

        assertEquals(listOf(EntryStatus.FINISHED, EntryStatus.WISHLIST), selected)
    }

    @Test
    fun wishlistRow_showsPosterTitleCreditMarkAsWatchedAndRemove_noBadgeNoDate() {
        setList(wishlistState(listOf(perfectDays)))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(MovieListTags.poster("w1"), useUnmergedTree = true)
            .assertExists()
        composeTestRule.onNodeWithText("Perfect Days").assertExists()
        composeTestRule.onNodeWithText("Wim Wenders · 2023").assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.markFinishedButton("w1"))
            .assertTextEquals("Mark as watched")
        composeTestRule.onNodeWithTag(MovieListTags.removeButton("w1")).assertTextEquals("Remove")
        composeTestRule.onNodeWithTag(MovieListTags.ratingBadge("w1"), useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithText("Watched ", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("2026", substring = true).assertDoesNotExist()
        assertEquals(0, coilTestRule.requestCount)
    }

    @Test
    fun wishlistRow_withAnAllowedPoster_loadsIt_andIgnoresAnotherHost() {
        setList(
            wishlistState(
                listOf(
                    perfectDays.copy(posterUrl = "https://image.tmdb.org/t/p/w185/abc.jpg"),
                    wish("w2", "Petite Maman").copy(posterUrl = "https://evil.example/x.jpg")
                )
            )
        )
        composeTestRule.waitForIdle()

        listOf("w1", "w2").forEach {
            composeTestRule.onNodeWithTag(MovieListTags.poster(it), useUnmergedTree = true)
                .assertExists()
        }
        assertEquals(1, coilTestRule.requestCount)
    }

    @Test
    fun wishlistRow_actionsReportTheMovieId() {
        val marked = mutableListOf<String>()
        val removed = mutableListOf<String>()
        val opened = mutableListOf<String>()
        setList(
            wishlistState(listOf(perfectDays)),
            onMarkFinished = { marked += it },
            onDeleteRequested = { removed += it },
            onMovieClicked = { opened += it }
        )

        composeTestRule.onNodeWithTag(MovieListTags.markFinishedButton("w1")).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.removeButton("w1")).performClick()
        composeTestRule.onNodeWithTag(MovieListTags.item("w1")).performClick()

        assertEquals(listOf("w1"), marked)
        assertEquals(listOf("w1"), removed)
        assertEquals(listOf("w1"), opened)
    }

    @Test
    fun wishlist_hidesDateSortAndRatingControls_keepsAddAndTheCountLine() {
        setList(
            wishlistState(
                listOf(perfectDays, wish("w2", "Tár"), wish("w3", "Monster"))
            ).copy(
                minRating = MinRatingFilter.EIGHT_PLUS,
                dateRange = DateRangeFilter.LAST_YEAR
            )
        )

        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).assertTextEquals("Add movie")
        composeTestRule.onNodeWithTag(MovieListTags.COUNT).assertTextEquals("3 movies")
        DateRangeFilter.entries.forEach {
            composeTestRule.onNodeWithTag(MovieListTags.filter(it)).assertDoesNotExist()
        }
        BookSort.entries.forEach {
            composeTestRule.onNodeWithTag(MovieListTags.sort(it)).assertDoesNotExist()
        }
        MinRatingFilter.entries.forEach {
            composeTestRule.onNodeWithTag(MovieListTags.minRating(it)).assertDoesNotExist()
        }
        composeTestRule.onNodeWithText("Minimum rating").assertDoesNotExist()
        composeTestRule.onNodeWithText("Sort by").assertDoesNotExist()
        composeTestRule.onNodeWithText("Date watched").assertDoesNotExist()
    }

    @Test
    fun wishlist_countLine_singular() {
        setList(wishlistState(listOf(perfectDays)))

        composeTestRule.onNodeWithTag(MovieListTags.COUNT).assertTextEquals("1 movie")
    }

    @Test
    fun wishlist_search_countLineReadsNOfMMatchingTheSearch() {
        setList(wishlistState(listOf(perfectDays), total = 2).copy(isSearchActive = true))

        composeTestRule.onNodeWithTag(MovieListTags.COUNT)
            .assertTextEquals("1 of 2 movies matching the search")
    }

    @Test
    fun wishlist_searchWithoutMatches_showsTheSearchEmptyMessage() {
        setList(wishlistState(emptyList(), total = 2).copy(isSearchActive = true))

        composeTestRule.onNodeWithTag(MovieListTags.SEARCH_EMPTY)
            .assertTextEquals("No movies match your search.")
        composeTestRule.onNodeWithText(wishlistEmptyText).assertDoesNotExist()
    }

    @Test
    fun wishlist_empty_showsItsTextWithAdd_evenWithAMinimumKeptForWatched() {
        setList(wishlistState(emptyList()).copy(minRating = MinRatingFilter.EIGHT_PLUS))

        composeTestRule.onNodeWithTag(MovieListTags.EMPTY_STATE)
            .assertTextEquals(wishlistEmptyText)
        composeTestRule.onNodeWithTag(MovieListTags.FILTER_EMPTY).assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieListTags.ADD_BUTTON).assertExists()
    }

    @Test
    fun watchedTab_keepsItsControlsBadgeDateReviewAndNoMarkAsWatched() {
        setList(MovieListUiState(movies = listOf(pastLives), totalCount = 1, isLoading = false))

        composeTestRule.onNodeWithTag(MovieListTags.sort(BookSort.DATE_FINISHED_DESC))
            .assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.minRating(MinRatingFilter.ALL)).assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.filter(DateRangeFilter.ALL_TIME))
            .assertExists()
        composeTestRule.onNodeWithTag(MovieListTags.ratingBadge("m1"), useUnmergedTree = true)
            .assertExists()
        composeTestRule.onNodeWithText("Watched 2025-02-22").assertExists()
        composeTestRule.onNodeWithText("Quiet and precise.").assertExists()
        composeTestRule.onNodeWithText("No movies yet. Add one to get started.")
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(MovieListTags.markFinishedButton("m1")).assertDoesNotExist()
    }

    @Test
    fun tabTags_matchTheSpec_andTheSharedLibraryTags() {
        val movie = LibraryTags("movie_list")

        assertEquals("movie_list_tab_finished", MovieListTags.TAB_FINISHED)
        assertEquals("movie_list_tab_wishlist", MovieListTags.TAB_WISHLIST)
        assertEquals("movie_list_mark_finished_button_w1", MovieListTags.markFinishedButton("w1"))
        assertEquals(MovieListTags.TAB_FINISHED, movie.tab(EntryStatus.FINISHED))
        assertEquals(MovieListTags.TAB_WISHLIST, movie.tab(EntryStatus.WISHLIST))
        assertEquals(MovieListTags.markFinishedButton("w1"), movie.markFinishedButton("w1"))
    }
}

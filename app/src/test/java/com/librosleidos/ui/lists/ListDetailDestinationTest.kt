package com.librosleidos.ui.lists

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.SharedList
import com.librosleidos.ui.MainDispatcherRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec shared-book-lists "Movie List Detail": kind resolution, loading and unavailable list. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ListDetailDestinationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class Lists(private val flow: Flow<List<SharedList>>) :
        com.librosleidos.domain.port.SharedListRepository by FakeLists() {
        override fun observeLists(): Flow<List<SharedList>> = flow
    }

    private fun show(flow: Flow<List<SharedList>>) {
        val kindViewModel = ListKindViewModel("l1", Lists(flow))
        composeTestRule.setContent {
            ListDetailDestination(
                kindViewModel = kindViewModel,
                bookDetail = { Text("book detail") },
                movieDetail = { Text("movie detail") }
            )
        }
    }

    @Test
    fun showsTheSpinnerUntilTheListsFlowEmits() {
        val lists = MutableSharedFlow<List<SharedList>>()
        show(lists)

        composeTestRule.onNodeWithTag(ListsTags.LOADING).assertExists()
        composeTestRule.onNodeWithText("book detail").assertDoesNotExist()
    }

    @Test
    fun aMovieListShowsTheMovieDetail() {
        show(flowOf(listOf(SharedList("l1", "Films", ListKind.MOVIES))))

        composeTestRule.onNodeWithText("movie detail").assertExists()
        composeTestRule.onNodeWithText("book detail").assertDoesNotExist()
    }

    @Test
    fun aBookListShowsTheBookDetail() {
        show(flowOf(listOf(SharedList("l1", "Club"))))

        composeTestRule.onNodeWithText("book detail").assertExists()
        composeTestRule.onNodeWithText("movie detail").assertDoesNotExist()
    }

    @Test
    fun anUnknownListIsNotAvailable() {
        show(flowOf(listOf(SharedList("other", "Club"))))

        composeTestRule.onNodeWithTag(ListsTags.UNAVAILABLE)
            .assertTextEquals("This list is not available.")
        composeTestRule.onNodeWithText("book detail").assertDoesNotExist()
        composeTestRule.onNodeWithTag(ListsTags.LOADING).assertDoesNotExist()
    }
}

package com.librosleidos.ui.stats

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.domain.model.Book
import com.librosleidos.domain.usecase.FakeBookRepository
import com.librosleidos.domain.usecase.GetEntryStatsUseCase
import com.librosleidos.ui.MainDispatcherRule
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Reading-stats task 3.3: the route binds the ViewModel state to the screen. S2, S4. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp")
class StatsRouteTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `shows the view model rows and forwards Back`() {
        val books = List(3) { Book("$it", "t", "a", null, null, "", LocalDate.parse("2024-03-01")) }
        val viewModel = StatsViewModel(GetEntryStatsUseCase(FakeBookRepository(books)))
        var backs = 0
        composeTestRule.setContent {
            StatsRoute(viewModel, StatsCopy.BOOKS, StatsTags.BOOKS, onBack = { backs++ })
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(StatsTags.BOOKS.count(2024), useUnmergedTree = true)
            .assertTextEquals("3")
        composeTestRule.onNodeWithTag(StatsTags.BOOKS.backButton).performClick()
        assertEquals(1, backs)
    }
}

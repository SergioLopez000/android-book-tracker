package com.librosleidos.ui.stats

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Reading-stats tasks 3.1 / 3.2 / 3.3 (design D3, D4, D8, D9). Spec:
 * library-statistics "Per-Year Count", "Proportional Bars", "Statistics
 * Accessibility", "Empty Statistics". S2, S4, S5, S6.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp")
class StatsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val tags = StatsTags.BOOKS

    private fun show(
        state: StatsUiState,
        copy: StatsCopy = StatsCopy.BOOKS,
        onBack: () -> Unit = {
        }
    ) {
        composeTestRule.setContent { StatsScreen(state, copy, tags, onBack) }
    }

    private val rows =
        listOf(StatsRow(2024, 12, 1f), StatsRow(2023, 6, 0.5f), StatsRow(2021, 1, 0.1f))

    @Test
    fun `rows show year and count with the merged TalkBack label`() {
        show(StatsUiState(false, rows))

        composeTestRule.onNodeWithTag(
            tags.row(2024)
        ).assertContentDescriptionEquals("2024: 12 books")
        composeTestRule.onNodeWithTag(tags.row(2021)).assertContentDescriptionEquals("2021: 1 book")
        composeTestRule.onNodeWithTag(
            tags.count(2024),
            useUnmergedTree = true
        ).assertTextEquals("12")
        composeTestRule.onNodeWithTag(tags.row(2024), useUnmergedTree = true)
            .assert(hasContentDescription("2024: 12 books"))
        composeTestRule.onAllNodesWithTag(tags.row(2022)).assertCountEquals(0)
    }

    @Test
    fun `bar of the busiest year fills its track and a half count is half as wide`() {
        show(StatsUiState(false, rows))

        val full = composeTestRule.onNodeWithTag(tags.bar(2024), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val half = composeTestRule.onNodeWithTag(tags.bar(2023), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue(full.width > 100.dp)
        assertEquals(full.width.value / 2, half.width.value, 1f)
    }

    @Test
    fun `the bar has no semantics of its own`() {
        show(StatsUiState(false, rows))

        val config = composeTestRule.onNodeWithTag(tags.bar(2024), useUnmergedTree = true)
            .fetchSemanticsNode().config
        assertTrue(!config.contains(SemanticsProperties.ContentDescription))
        assertTrue(!config.contains(SemanticsProperties.Text))
    }

    @Test
    fun `rows keep the given order`() {
        show(StatsUiState(false, rows))

        val tops = listOf(2024, 2023, 2021).map {
            composeTestRule.onNodeWithTag(tags.row(it)).getUnclippedBoundsInRoot().top
        }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun `empty state shows the message and no rows`() {
        show(StatsUiState(false, emptyList()), StatsCopy.MOVIES)

        composeTestRule.onNodeWithTag(tags.emptyState)
            .assertTextEquals("No movies to count yet. Add one to see your statistics.")
        composeTestRule.onAllNodesWithTag(tags.list).assertCountEquals(0)
    }

    @Test
    fun `loading shows only the indicator`() {
        show(StatsUiState())

        composeTestRule.onNodeWithTag(tags.loading).assertIsDisplayed()
        composeTestRule.onAllNodesWithTag(tags.emptyState).assertCountEquals(0)
        composeTestRule.onAllNodesWithTag(tags.list).assertCountEquals(0)
    }

    @Test
    fun `Back button calls onBack`() {
        var backs = 0
        show(StatsUiState(false, rows), onBack = { backs++ })

        composeTestRule.onNodeWithTag(tags.backButton).assert(hasText("Back")).performClick()
        assertEquals(1, backs)
    }

    @Test
    fun `forty years scroll and keep the count unclipped at 320dp`() {
        val years = (1985..2024).reversed().map { StatsRow(it, 1000 + it, 1f) }
        show(StatsUiState(false, years))

        composeTestRule.onNodeWithTag(tags.list).performScrollToNode(hasTestTag(tags.row(1985)))
        composeTestRule.onNodeWithTag(tags.row(1985)).assertIsDisplayed()
        val count = composeTestRule.onNodeWithTag(tags.count(1985), useUnmergedTree = true)
        count.assertTextEquals("2985")
        assertTrue(count.getUnclippedBoundsInRoot().right <= 320.dp)
        composeTestRule.onNodeWithTag(tags.backButton).assertIsDisplayed()
    }
}

package com.librosleidos.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.ui.theme.DarkRatingColors
import com.librosleidos.ui.theme.LocalRatingColors
import com.librosleidos.ui.theme.RatingColors
import com.librosleidos.ui.theme.RinconDeLecturaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Task 1.3 (design D8, D12). Spec: rating-scale "Rating Band Badge" (Low
 * band, Mid band, High band, Band boundaries), "Unrated Display" (Unrated
 * row), "Rating Accessibility Text" (Rated announcement, Unrated
 * announcement); app-theme "Rating Band Colors" (Band colors from the theme).
 *
 * The drawn band is read through the badge's test-only [RatingBadgeStyleKey]
 * semantics property; it is not mapped to any accessibility attribute.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RatingBadgeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val outline = Color(0xFF938F99)
    private val onSurfaceVariant = Color(0xFFCAC4D0)
    private val bandWords = listOf("low", "mid", "high", "band", "good", "bad", "poor")

    private fun showBadge(rating: Int?, size: RatingBadgeSize = RatingBadgeSize.Small) {
        composeTestRule.setContent {
            RinconDeLecturaTheme {
                RatingBadge(rating = rating, modifier = Modifier.testTag(BADGE), size = size)
            }
        }
    }

    private fun badgeStyle(): RatingBadgeStyle =
        composeTestRule.onNodeWithTag(BADGE).fetchSemanticsNode().config[RatingBadgeStyleKey]

    private fun badgeDescription(): List<String>? =
        composeTestRule.onNodeWithTag(BADGE).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.ContentDescription)

    private fun assertShowsText(vararg texts: String) {
        texts.forEach {
            composeTestRule.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    /** One merged node: the description only, no separately announced text. */
    private fun assertSingleAnnouncement(description: String, vararg visibleTexts: String) {
        assertEquals(listOf(description), badgeDescription())
        composeTestRule.onAllNodesWithContentDescription(description).assertCountEquals(1)
        composeTestRule.onNodeWithTag(BADGE)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Text))
        visibleTexts.forEach { composeTestRule.onAllNodesWithText(it).assertCountEquals(0) }
    }

    @Test
    fun lowBand_rating3_redOutlineWithNoFill() {
        showBadge(3)

        assertShowsText("3", "/10")
        assertSingleAnnouncement("Rating 3 of 10", "3", "/10")
        assertEquals(
            RatingBadgeStyle(
                band = RatingBand.LOW,
                shape = RatingBadgeShape.Outline,
                content = DarkRatingColors.low,
                container = Color.Transparent,
                border = DarkRatingColors.low
            ),
            badgeStyle()
        )
    }

    @Test
    fun midBand_rating6_blueFilledRoundedSquare() {
        showBadge(6)

        assertShowsText("6", "/10")
        assertSingleAnnouncement("Rating 6 of 10", "6", "/10")
        assertEquals(
            RatingBadgeStyle(
                band = RatingBand.MID,
                shape = RatingBadgeShape.Filled,
                content = DarkRatingColors.onMidContainer,
                container = DarkRatingColors.midContainer,
                border = DarkRatingColors.midContainer
            ),
            badgeStyle()
        )
    }

    @Test
    fun highBand_rating10_greenSolidPill() {
        showBadge(10)

        assertShowsText("10", "/10")
        assertSingleAnnouncement("Rating 10 of 10", "10")
        assertEquals(
            RatingBadgeStyle(
                band = RatingBand.HIGH,
                shape = RatingBadgeShape.Pill,
                content = DarkRatingColors.onHigh,
                container = DarkRatingColors.high,
                border = null
            ),
            badgeStyle()
        )
    }

    @Test
    fun bandBoundaries_eachRatingUsesItsBand() {
        val ratings = listOf(1, 4, 5, 7, 8, 10)
        composeTestRule.setContent {
            RinconDeLecturaTheme {
                ratings.forEach {
                    RatingBadge(rating = it, modifier = Modifier.testTag("badge_$it"))
                }
            }
        }

        val bands = ratings.map {
            composeTestRule.onNodeWithTag(
                "badge_$it"
            ).fetchSemanticsNode().config[RatingBadgeStyleKey].band
        }
        assertEquals(
            listOf(
                RatingBand.LOW,
                RatingBand.LOW,
                RatingBand.MID,
                RatingBand.MID,
                RatingBand.HIGH,
                RatingBand.HIGH
            ),
            bands
        )
        ratings.forEach {
            composeTestRule.onNodeWithTag("badge_$it").assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ContentDescription,
                    listOf("Rating $it of 10")
                )
            )
        }
    }

    @Test
    fun unrated_neutralDashedDashWithoutBandColor() {
        showBadge(null)

        assertShowsText("—")
        composeTestRule.onNodeWithText("/10", useUnmergedTree = true).assertDoesNotExist()
        assertSingleAnnouncement("Not rated", "—")
        val style = badgeStyle()
        assertEquals(
            RatingBadgeStyle(
                band = null,
                shape = RatingBadgeShape.Dashed,
                content = onSurfaceVariant,
                container = Color.Transparent,
                border = outline
            ),
            style
        )
        val bandColors =
            with(DarkRatingColors) { listOf(low, midContainer, onMidContainer, mid, high, onHigh) }
        assertFalse(listOf(style.content, style.container, style.border).any { it in bandColors })
    }

    @Test
    fun noBandNameInTextOrDescription() {
        val ratings = listOf(null, 1, 4, 5, 7, 8, 10)
        composeTestRule.setContent {
            RinconDeLecturaTheme {
                ratings.forEach {
                    RatingBadge(rating = it, modifier = Modifier.testTag("badge_$it"))
                }
            }
        }

        ratings.forEach { rating ->
            val node = composeTestRule.onNodeWithTag("badge_$rating").fetchSemanticsNode()
            val unmergedTexts = composeTestRule.onNodeWithTag(
                "badge_$rating",
                useUnmergedTree = true
            )
                .fetchSemanticsNode().children
                .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
                .map { it.text }
            val spoken = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            val all = (spoken + unmergedTexts).joinToString(" ").lowercase()
            bandWords.forEach { word -> assertFalse("'$word' in '$all'", word in all) }
            assertNull(node.config.getOrNull(SemanticsProperties.StateDescription))
        }
    }

    @Test
    fun colorsComeFromTheTheme() {
        val custom = RatingColors(
            low = Color(0xFF000001),
            midContainer = Color(0xFF000002),
            onMidContainer = Color(0xFF000003),
            mid = Color(0xFF000004),
            high = Color(0xFF000005),
            onHigh = Color(0xFF000006)
        )
        composeTestRule.setContent {
            RinconDeLecturaTheme {
                CompositionLocalProvider(LocalRatingColors provides custom) {
                    listOf(3, 6, 9).forEach {
                        RatingBadge(rating = it, modifier = Modifier.testTag("badge_$it"))
                    }
                }
            }
        }

        fun style(rating: Int) = composeTestRule.onNodeWithTag(
            "badge_$rating"
        ).fetchSemanticsNode().config[RatingBadgeStyleKey]
        assertEquals(custom.low, style(3).content)
        assertEquals(custom.low, style(3).border)
        assertEquals(custom.midContainer, style(6).container)
        assertEquals(custom.onMidContainer, style(6).content)
        assertEquals(custom.high, style(9).container)
        assertEquals(custom.onHigh, style(9).content)
    }

    @Test
    fun largeSize_rendersTheSameTextBandAndDescription() {
        showBadge(7, RatingBadgeSize.Large)

        assertShowsText("7", "/10")
        assertSingleAnnouncement("Rating 7 of 10", "7", "/10")
        assertEquals(RatingBand.MID, badgeStyle().band)
        assertEquals(RatingBadgeShape.Filled, badgeStyle().shape)
    }

    @Test
    fun largeSize_unratedShowsDashAndSuffix() {
        showBadge(null, RatingBadgeSize.Large)

        assertShowsText("—", "/10")
        assertSingleAnnouncement("Not rated", "—", "/10")
        assertEquals(RatingBadgeShape.Dashed, badgeStyle().shape)
    }

    private companion object {
        const val BADGE = "badge"
    }
}

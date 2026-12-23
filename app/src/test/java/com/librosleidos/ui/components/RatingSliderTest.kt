package com.librosleidos.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.ui.theme.RinconDeLecturaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Task 1.4 (design D7, D12). Spec: rating-scale "Stepped Slider Input" (Set
 * a value, Bounds, Readout follows the band) and "Empty Rating and Clear"
 * (New book starts empty, First tap from empty, Clear empties the rating).
 *
 * A stateful host hoists the value like the edit screen will, and records
 * every value the slider emits.
 *
 * Taps are placed through the host's layout bounds (the slider fills its
 * width) at the slider's vertical centre: the Material3 slider's semantics
 * node is reported wider than its touch area, so offsets taken from it can
 * land outside the window.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RatingSliderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val emitted = mutableListOf<Int?>()

    private fun showSlider(initial: Int?) {
        composeTestRule.setContent {
            RinconDeLecturaTheme {
                var value by remember { mutableStateOf(initial) }
                RatingSlider(
                    value = value,
                    modifier = Modifier.testTag(HOST),
                    onValueChange = {
                        emitted += it
                        value = it
                    }
                )
            }
        }
    }

    private fun slider() =
        composeTestRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))

    private fun readoutStyle(): RatingBadgeStyle = composeTestRule.onNode(
        SemanticsMatcher.keyIsDefined(RatingBadgeStyleKey),
        useUnmergedTree = true
    )
        .fetchSemanticsNode().config[RatingBadgeStyleKey]

    private fun assertSliderState(expected: String) {
        slider().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected)
        )
    }

    private fun assertVisible(vararg texts: String) {
        texts.forEach {
            composeTestRule.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    private fun setProgress(value: Float) {
        slider().performSemanticsAction(SemanticsActions.SetProgress) { it(value) }
    }

    /** The readout and the status text are hidden: only the slider speaks. */
    private fun assertReadoutNotAnnounced() {
        composeTestRule.onAllNodesWithContentDescription(
            "Rating",
            substring = true
        ).assertCountEquals(0)
        composeTestRule.onAllNodesWithContentDescription(RatingText.NOT_RATED).assertCountEquals(0)
        composeTestRule.onNodeWithText(RatingText.NOT_RATED).assertDoesNotExist()
    }

    private fun assertEmptyState() {
        assertVisible("—", "/10", RatingText.NOT_RATED)
        assertEquals(null, readoutStyle().band)
        assertEquals(RatingBadgeShape.Dashed, readoutStyle().shape)
        composeTestRule.onNodeWithContentDescription("Clear rating").assertDoesNotExist()
        composeTestRule.onNodeWithText("Clear", useUnmergedTree = true).assertDoesNotExist()
        assertSliderState(RatingText.NOT_RATED)
        composeTestRule.onNodeWithTag(
            RatingSliderTags.THUMB,
            useUnmergedTree = true
        ).assertDoesNotExist()
        assertReadoutNotAnnounced()
    }

    /** Tap at [x] (host-local px, or computed from the host width) on the slider's centre line. */
    private fun tapSlider(x: (width: Float, inset: Float) -> Float) {
        val host = composeTestRule.onNodeWithTag(HOST)
        val hostTop = host.getUnclippedBoundsInRoot().top
        val sliderBounds = slider().getUnclippedBoundsInRoot()
        val sliderCenter = (sliderBounds.top + sliderBounds.bottom) / 2
        host.performTouchInput {
            val y = (sliderCenter - hostTop).toPx()
            click(Offset(x(width.toFloat(), RatingSliderThumbSize.toPx() / 2), y))
        }
    }

    /** Tap the slider at the stop for [rating], inside the half-thumb insets of the track. */
    private fun tapStop(rating: Int) = tapSlider { width, inset ->
        inset +
            (width - 2 * inset) * (rating - 1) / 9f
    }

    @Test
    fun rangeLabels_shownUnderTheTrackAndDecorative() {
        showSlider(null)

        val sliderBottom = slider().getUnclippedBoundsInRoot().bottom
        listOf("1–4", "5–7", "8–10").forEach { label ->
            val node = composeTestRule.onNodeWithText(label, useUnmergedTree = true)
            node.assertIsDisplayed()
            assertTrue(
                "$label is under the track",
                node.getUnclippedBoundsInRoot().top >= sliderBottom
            )
            composeTestRule.onNodeWithText(label).assertDoesNotExist()
        }
    }

    @Test
    fun newRating_startsEmpty() {
        showSlider(null)

        assertEmptyState()
        assertTrue(emitted.isEmpty())
    }

    @Test
    fun setProgress7_emits7AndUpdatesReadoutAndState() {
        showSlider(null)

        setProgress(7f)

        assertEquals(listOf<Int?>(7), emitted)
        assertVisible("7", "/10")
        assertEquals(RatingBand.MID, readoutStyle().band)
        assertSliderState("7 of 10")
        composeTestRule.onNodeWithTag(RatingSliderTags.THUMB, useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText(
            RatingText.NOT_RATED,
            useUnmergedTree = true
        ).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Clear rating").assertIsDisplayed()
        assertReadoutNotAnnounced()
    }

    @Test
    fun firstTapFromEmpty_atFirstStop_sets1() {
        showSlider(null)

        tapSlider { _, _ -> 0f }

        assertEquals(listOf<Int?>(1), emitted)
        assertSliderState("1 of 10")
        assertVisible("1", "/10")
    }

    @Test
    fun firstTapFromEmpty_atLastStop_sets10() {
        showSlider(null)

        tapSlider { width, _ -> width - 1f }

        assertEquals(listOf<Int?>(10), emitted)
        assertSliderState("10 of 10")
    }

    @Test
    fun firstTapFromEmpty_atStopThree_sets3() {
        showSlider(null)

        tapStop(3)

        assertEquals(listOf<Int?>(3), emitted)
        assertSliderState("3 of 10")
        assertEquals(RatingBand.LOW, readoutStyle().band)
    }

    @Test
    fun fractionalProgress_emitsAnInteger() {
        showSlider(null)

        setProgress(7.4f)

        assertEquals(listOf<Int?>(7), emitted)
        assertSliderState("7 of 10")
    }

    @Test
    fun bounds_valuesBeyondTheEndsStayWithinOneToTen() {
        showSlider(5)

        setProgress(-3f)
        setProgress(42f)

        assertEquals(listOf<Int?>(1, 10), emitted)
        assertSliderState("10 of 10")
    }

    @Test
    fun drag_emitsEachIntegerStopOnceUpToTheEnd() {
        showSlider(5)

        val host = composeTestRule.onNodeWithTag(HOST)
        val sliderBounds = slider().getUnclippedBoundsInRoot()
        val y = (sliderBounds.top + sliderBounds.bottom) / 2 - host.getUnclippedBoundsInRoot().top
        host.performTouchInput { swipe(Offset(width / 2f, y.toPx()), Offset(width - 1f, y.toPx())) }

        assertEquals(emitted.distinct(), emitted)
        assertEquals(emitted.filterNotNull().sorted(), emitted)
        assertTrue(emitted.filterNotNull().all { it in 1..10 })
        assertEquals(10, emitted.last())
        assertSliderState("10 of 10")
    }

    /**
     * A scroll of the form that starts on the empty slider is not a tap: it sets no rating (e2e run
     * 51043737199: the swipe that scrolled to "Save" began on the just-cleared slider and rated the book).
     */
    @Test
    fun scrollStartingOnTheEmptySlider_setsNoRating() {
        composeTestRule.setContent {
            RinconDeLecturaTheme {
                var value by remember { mutableStateOf<Int?>(null) }
                Column(
                    modifier = Modifier
                        .testTag(SCROLL_HOST)
                        .verticalScroll(rememberScrollState())
                ) {
                    RatingSlider(
                        value = value,
                        modifier = Modifier.testTag(HOST),
                        onValueChange = {
                            emitted += it
                            value = it
                        }
                    )
                    Spacer(modifier = Modifier.height(2000.dp))
                }
            }
        }
        val sliderBounds = slider().getUnclippedBoundsInRoot()
        val scrollHost = composeTestRule.onNodeWithTag(SCROLL_HOST)
        val y =
            (sliderBounds.top + sliderBounds.bottom) / 2 - scrollHost.getUnclippedBoundsInRoot().top

        scrollHost.performTouchInput {
            val start = Offset(width / 2f, y.toPx())
            swipe(start, start - Offset(0f, 300f))
        }

        assertTrue("emitted $emitted", emitted.isEmpty())
        assertSliderState(RatingText.NOT_RATED)
    }

    /** A 45° form scroll that starts on the empty slider is still a scroll: no rating. */
    @Test
    fun diagonalScrollStartingOnTheEmptySlider_setsNoRating() {
        assertScrollSetsNoRating(step = Offset(3f, -3f), steps = 40)
    }

    /** A flatter (about 34° from horizontal) form scroll from the empty slider sets no rating. */
    @Test
    fun flatDiagonalScrollStartingOnTheEmptySlider_setsNoRating() {
        assertScrollSetsNoRating(step = Offset(4.5f, -3f), steps = 40)
    }

    /** A fast 45° flick of the form from the empty slider sets no rating. */
    @Test
    fun diagonalFlickStartingOnTheEmptySlider_setsNoRating() {
        assertScrollSetsNoRating(step = Offset(30f, -30f), steps = 5)
    }

    private fun assertScrollSetsNoRating(step: Offset, steps: Int) {
        val scroll = ScrollState(0)
        composeTestRule.setContent {
            RinconDeLecturaTheme {
                var value by remember { mutableStateOf<Int?>(null) }
                Column(modifier = Modifier.testTag(SCROLL_HOST).verticalScroll(scroll)) {
                    RatingSlider(
                        value = value,
                        modifier = Modifier.testTag(HOST),
                        onValueChange = {
                            emitted += it
                            value = it
                        }
                    )
                    Spacer(modifier = Modifier.height(2000.dp))
                }
            }
        }
        val sliderBounds = slider().getUnclippedBoundsInRoot()
        val scrollHost = composeTestRule.onNodeWithTag(SCROLL_HOST)
        val y =
            (sliderBounds.top + sliderBounds.bottom) / 2 - scrollHost.getUnclippedBoundsInRoot().top

        scrollHost.performTouchInput {
            down(Offset(width / 2f, y.toPx()))
            repeat(steps) { moveBy(step) }
            up()
        }

        assertTrue("form scrolled", scroll.value > 0)
        assertTrue("emitted $emitted", emitted.isEmpty())
        assertSliderState(RatingText.NOT_RATED)
    }

    /** Host-local y of the slider's centre line, in px. */
    private fun sliderCenterY(): Float {
        val hostTop = composeTestRule.onNodeWithTag(HOST).getUnclippedBoundsInRoot().top
        val sliderBounds = slider().getUnclippedBoundsInRoot()
        val center = (sliderBounds.top + sliderBounds.bottom) / 2 - hostTop
        return with(composeTestRule.density) { center.toPx() }
    }

    /**
     * Review R3-001: a deliberate horizontal drag past the touch slop that stays on stop 1 rates
     * the empty slider 1 (only a vertical scroll is not a tap).
     */
    @Test
    fun horizontalDragFromEmpty_stayingOnTheFirstStop_sets1() {
        showSlider(null)
        val y = sliderCenterY()

        composeTestRule.onNodeWithTag(HOST).performTouchInput {
            val slop = viewConfiguration.touchSlop
            down(Offset(0f, y))
            moveBy(Offset(slop * 3 / 4, 0f))
            moveBy(Offset(slop * 3 / 4, 0f))
            up()
        }

        assertEquals(listOf<Int?>(1), emitted)
        assertSliderState("1 of 10")
    }

    /**
     * Review advisory (review-f8515c010df33f24): only the first pointer is tracked, so a second
     * finger that lands elsewhere and moves vertically past the slop neither blocks the tap of
     * the first finger nor moves the stop it rates.
     */
    @Test
    fun secondFingerScrolling_doesNotChangeTheFirstFingerTapFromEmpty() {
        showSlider(null)
        val y = sliderCenterY()

        composeTestRule.onNodeWithTag(HOST).performTouchInput {
            val slop = viewConfiguration.touchSlop
            down(0, Offset(0f, y))
            down(1, Offset(width - 1f, y))
            moveTo(1, Offset(width - 1f, y + slop * 3))
            up(1)
            up(0)
        }

        assertEquals(listOf<Int?>(1), emitted)
        assertSliderState("1 of 10")
    }

    /** Review R3-002: a tap with sub-slop jitter at stop 1 still rates the empty slider 1. */
    @Test
    fun jitterTapFromEmpty_atFirstStop_sets1() {
        showSlider(null)
        val y = sliderCenterY()

        composeTestRule.onNodeWithTag(HOST).performTouchInput {
            down(Offset(0f, y))
            moveBy(Offset(2f, 2f))
            up()
        }

        assertEquals(listOf<Int?>(1), emitted)
        assertSliderState("1 of 10")
    }

    /** A vertical swipe on the empty slider is not a tap, even with no scroll container around it. */
    @Test
    fun verticalSwipeOnTheEmptySlider_setsNoRating() {
        showSlider(null)
        val y = sliderCenterY()

        composeTestRule.onNodeWithTag(HOST).performTouchInput {
            val start = Offset(width / 2f, y)
            swipe(start, start + Offset(0f, 300f))
        }

        assertTrue("emitted $emitted", emitted.isEmpty())
        assertSliderState(RatingText.NOT_RATED)
    }

    @Test
    fun clear_emptiesTheRatingAndFocusesTheSlider() {
        showSlider(7)
        composeTestRule.onNodeWithContentDescription("Clear rating")
            .assertHasClickAction()
            .assertHeightIsAtLeast(48.dp)
            .assertTextEquals("Clear")

        composeTestRule.onNodeWithContentDescription("Clear rating").performClick()

        assertEquals(listOf<Int?>(null), emitted)
        assertEmptyState()
        slider().assertIsFocused()
    }

    @Test
    fun readoutFollowsTheBand_from4To8() {
        showSlider(4)
        assertEquals(RatingBand.LOW, readoutStyle().band)
        assertVisible("4")

        setProgress(8f)

        assertEquals(RatingBand.HIGH, readoutStyle().band)
        assertEquals(RatingBadgeShape.Pill, readoutStyle().shape)
        assertVisible("8")
        assertSliderState("8 of 10")
    }

    private companion object {
        const val HOST = "rating_slider_host"
        const val SCROLL_HOST = "rating_slider_scroll_host"
    }
}

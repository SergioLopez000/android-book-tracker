package com.librosleidos.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.librosleidos.ui.theme.LocalRatingColors
import com.librosleidos.ui.theme.RatingColors
import kotlin.math.abs
import kotlin.math.roundToInt

/** Thumb slot size; half of it is the track inset at each end. */
internal val RatingSliderThumbSize = 24.dp

internal object RatingSliderTags {
    /** Tag of the drawn thumb; absent while the rating is empty. */
    const val THUMB = "rating_slider_thumb"
}

/**
 * Optional test tags for the slider node, the readout and the "Clear" action
 * (design D10), so a screen can expose them as `<screen>_<element>` tags.
 */
data class RatingSliderTestTags(val slider: String, val readout: String, val clear: String)

private fun Modifier.optionalTestTag(tag: String?): Modifier =
    if (tag == null) this else testTag(tag)

private object SliderScale {
    const val STOPS = RatingScale.MAX - RatingScale.MIN
    const val HALF_STEP = 0.5f
}
private val ThumbDotRadius = 10.dp
private val TrackHeight = 8.dp
private val BandGap = 4.dp
private val StopDotRadius = 2.dp
private val ReadoutSpacing = 16.dp
private val MinTouchTarget = 48.dp
private val RangeLabelSize = 12.sp

/**
 * Stepped 1–10 rating input (design D7, D12; spec rating-scale "Stepped
 * Slider Input", "Empty Rating and Clear"). Stateless: [value] is null when
 * unrated, and [onValueChange] receives an integer 1..10, or null from
 * "Clear".
 *
 * Above the track, a large readout ([RatingBadge] in its band style) with
 * "Not rated" or a "Clear" action; under it, the decorative range labels
 * "1–4", "5–7", "8–10" in their band colors. The readout and the labels are
 * hidden from accessibility: only the slider speaks ("7 of 10" / "Not
 * rated"). When empty, no thumb and no fill are drawn. [testTags], when
 * given, tags the slider node, the readout and "Clear".
 */
@Composable
fun RatingSlider(
    value: Int?,
    onValueChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    testTags: RatingSliderTestTags? = null
) {
    val colors = LocalRatingColors.current
    val focusRequester = remember { FocusRequester() }
    val emissions = remember { EmissionTracker() }
    SideEffect { emissions.lastSent = value }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    // Drag events arrive faster than recomposition: send each integer once.
    val emit: (Int?) -> Unit = { next ->
        if (next != emissions.lastSent) {
            emissions.lastSent = next
            emissions.sinceDown = true
            currentOnValueChange(next)
        }
    }
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .optionalTestTag(testTags?.readout)
                    .clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(ReadoutSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RatingBadge(rating = value, size = RatingBadgeSize.Large)
                if (value == null) {
                    Text(
                        text = RatingText.NOT_RATED,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            if (value != null) {
                TextButton(
                    onClick = {
                        emit(null)
                        focusRequester.requestFocus()
                    },
                    modifier = Modifier
                        .heightIn(min = MinTouchTarget)
                        .optionalTestTag(testTags?.clear)
                        .semantics { contentDescription = "Clear rating" }
                ) {
                    Text("Clear")
                }
            }
        }
        val background = MaterialTheme.colorScheme.background
        val rail = MaterialTheme.colorScheme.outline
        val sliderState = rememberSliderState(
            value = (value ?: RatingScale.MIN).toFloat(),
            steps = SliderScale.STOPS - 1,
            trackRange = RatingScale.MIN.toFloat()..RatingScale.MAX.toFloat()
        )
        // The hoisted value is the source of truth; the slider only reports moves.
        SideEffect { sliderState.value = (value ?: RatingScale.MIN).toFloat() }
        Slider(
            state = sliderState,
            onValueChange = { raw: Float ->
                emit(raw.roundToInt().coerceIn(RatingScale.MIN, RatingScale.MAX))
            },
            modifier = Modifier
                .fillMaxWidth()
                .optionalTestTag(testTags?.slider)
                .pointerInput(emissions) { setTappedValueWhenEmpty(emissions, emit) }
                .focusRequester(focusRequester)
                .semantics {
                    stateDescription =
                        value?.let { "$it of ${RatingScale.MAX}" } ?: RatingText.NOT_RATED
                },
            thumb = { RatingThumb(value, colors, background) },
            track = {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TrackHeight)
                ) { drawRatingTrack(value, colors, rail, background) }
            }
        )
        RangeLabels(colors)
    }
}

/** Last value sent to the caller and whether the current gesture already sent one. */
private class EmissionTracker {
    var lastSent: Int? = null
    var sinceDown = false
}

/**
 * Design D7 fallback. While the rating is empty the slider sits at 1, so the
 * Material3 slider reports nothing for a tap at stop 1 (the value does not
 * change). After the slider handled the gesture (final pass), if nothing was
 * sent yet and the rating is still empty, send the stop under the release
 * point. A vertical scroll is not a tap: a gesture whose first pointer moved
 * vertically past the touch slop (for example a scroll of the form that
 * started on the slider) sends nothing, while a horizontal drag that stays on
 * stop 1 still rates it. Only the first pointer (the down id) is tracked.
 * Observes only, consumes nothing.
 */
private suspend fun PointerInputScope.setTappedValueWhenEmpty(
    tracker: EmissionTracker,
    emit: (Int?) -> Unit
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        tracker.sinceDown = false
        var scrolled = false
        var position = down.position
        do {
            val event = awaitPointerEvent(PointerEventPass.Final)
            event.changes.firstOrNull { it.id == down.id }?.let { position = it.position }
            if (isVerticalPastSlop(position - down.position, viewConfiguration.touchSlop)) {
                scrolled = true
            }
        } while (event.changes.any { it.pressed })
        val stillEmpty = !tracker.sinceDown && tracker.lastSent == null
        if (stillEmpty && !scrolled) emit(stopAt(position.x, size.width.toFloat()))
    }
}

/** True when [delta] is a vertical move past [slop]: a scroll, not a tap or a horizontal drag. */
private fun isVerticalPastSlop(delta: Offset, slop: Float): Boolean =
    abs(delta.y) > slop && abs(delta.y) > abs(delta.x)

private fun PointerInputScope.stopAt(x: Float, width: Float): Int {
    val inset = RatingSliderThumbSize.toPx() / 2
    val fraction = ((x - inset) / (width - 2 * inset)).coerceIn(0f, 1f)
    return RatingScale.MIN + (fraction * SliderScale.STOPS).roundToInt()
}

@Composable
private fun RatingThumb(value: Int?, colors: RatingColors, background: Color) {
    if (value == null) {
        Spacer(modifier = Modifier.size(RatingSliderThumbSize))
    } else {
        val line = colors.lineColor(ratingBand(value))
        Canvas(
            modifier = Modifier
                .size(RatingSliderThumbSize)
                .testTag(RatingSliderTags.THUMB)
        ) {
            drawCircle(color = background)
            drawCircle(color = line, radius = ThumbDotRadius.toPx())
        }
    }
}

/**
 * One rail per band with a gap at the band edges (between 4|5 and 7|8); each
 * band fills in its own line color up to [value]. Empty: rail only.
 */
private fun DrawScope.drawRatingTrack(
    value: Int?,
    colors: RatingColors,
    rail: Color,
    background: Color
) {
    val stroke = size.height
    val centerY = size.height / 2
    val halfGap = BandGap.toPx() / 2
    fun x(stop: Float) = size.width * stop / SliderScale.STOPS
    val filledTo = value?.let { (it - RatingScale.MIN).toFloat() }
    RatingBand.entries.forEach { band ->
        val start = (band.range.first - RatingScale.MIN - SliderScale.HALF_STEP).coerceAtLeast(0f)
        val end = (band.range.last - RatingScale.MIN + SliderScale.HALF_STEP).coerceAtMost(
            SliderScale.STOPS.toFloat()
        )
        val left = x(start) + if (start > 0f) halfGap else 0f
        val right = x(end) - if (end < SliderScale.STOPS) halfGap else 0f
        drawLine(rail, Offset(left, centerY), Offset(right, centerY), stroke)
        if (filledTo != null && filledTo > start) {
            val fillRight = if (filledTo >= end) right else x(filledTo)
            drawLine(
                colors.lineColor(band),
                Offset(left, centerY),
                Offset(fillRight, centerY),
                stroke
            )
        }
    }
    for (stop in 0..SliderScale.STOPS) {
        drawCircle(
            background,
            radius = StopDotRadius.toPx(),
            center = Offset(x(stop.toFloat()), centerY)
        )
    }
}

/** Decorative "1–4 / 5–7 / 8–10" labels centered under each band of the track. */
@Composable
private fun RangeLabels(colors: RatingColors) {
    Layout(
        content = {
            RatingBand.entries.forEach { band ->
                Text(
                    text = "${band.range.first}–${band.range.last}",
                    color = colors.lineColor(band),
                    fontSize = RangeLabelSize
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {}
    ) { measurables, constraints ->
        val placeables = measurables.map {
            it.measure(constraints.copy(minWidth = 0, minHeight = 0))
        }
        val width = constraints.maxWidth
        val inset = RatingSliderThumbSize.toPx() / 2
        layout(width, placeables.maxOf { it.height }) {
            placeables.forEachIndexed { index, placeable ->
                val range = RatingBand.entries[index].range
                val center = (range.first + range.last) / 2f - RatingScale.MIN
                val centerX = inset + (width - 2 * inset) * center / SliderScale.STOPS
                val left = (centerX - placeable.width / 2f).roundToInt().coerceIn(
                    0,
                    width - placeable.width
                )
                placeable.place(left, 0)
            }
        }
    }
}

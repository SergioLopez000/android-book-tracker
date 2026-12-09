package com.librosleidos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.librosleidos.ui.theme.LocalRatingColors

/** Visible and spoken rating copy (English, spec S7). */
internal object RatingText {
    const val NOT_RATED = "Not rated"
    const val UNRATED_MARK = "—"
    const val SUFFIX = "/${RatingScale.MAX}"
}

/** Small: list and shared-list rows. Large: the edit-screen readout. */
enum class RatingBadgeSize { Small, Large }

/** Badge outline per band (design D8); the unrated badge is [Dashed]. */
internal enum class RatingBadgeShape { Outline, Filled, Pill, Dashed }

/** The resolved look of one badge: band (null when unrated), shape and colors. */
internal data class RatingBadgeStyle(
    val band: RatingBand?,
    val shape: RatingBadgeShape,
    val content: Color,
    val container: Color,
    val border: Color?
)

/**
 * Test-only semantics property carrying the drawn [RatingBadgeStyle]. Custom
 * keys are not mapped to accessibility attributes, so nothing about the band
 * is announced (spec: no band names).
 */
internal val RatingBadgeStyleKey = SemanticsPropertyKey<RatingBadgeStyle>("RatingBadgeStyle")

private class BadgeDimensions(
    val minSize: DpSize,
    val padding: PaddingValues,
    val cornerRadius: Dp,
    val borderWidth: Dp,
    val numberStyle: TextStyle,
    val suffixSize: TextUnit
)

private val SmallBadge = BadgeDimensions(
    minSize = DpSize(56.dp, 32.dp),
    padding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    cornerRadius = 8.dp,
    borderWidth = 1.5.dp,
    numberStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    suffixSize = 12.sp
)

private val LargeBadge = BadgeDimensions(
    minSize = DpSize(120.dp, 60.dp),
    padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
    cornerRadius = 12.dp,
    borderWidth = 2.dp,
    numberStyle = TextStyle(fontSize = 45.sp, fontWeight = FontWeight.Normal),
    suffixSize = 16.sp
)

private val DashOn = 4.dp
private val DashOff = 3.dp

/**
 * Rating badge (design D8, D12; spec rating-scale "Rating Band Badge",
 * "Unrated Display", "Rating Accessibility Text"). Shows [rating] (1..10)
 * followed by "/10"; 1–4 red outline, 5–7 blue fill, 8–10 green solid pill,
 * colors read from [LocalRatingColors]. A null [rating] shows a neutral
 * dashed "—" ([RatingBadgeSize.Large] also writes "/10", as the readout).
 *
 * One accessibility node: "Rating N of 10" or "Not rated"; the visible texts
 * are not announced separately and no band name is ever exposed.
 */
@Composable
fun RatingBadge(
    rating: Int?,
    modifier: Modifier = Modifier,
    size: RatingBadgeSize = RatingBadgeSize.Small
) {
    val style = ratingBadgeStyle(rating)
    val dimensions = if (size == RatingBadgeSize.Small) SmallBadge else LargeBadge
    Row(
        modifier = modifier
            .clearAndSetSemantics {
                contentDescription = ratingDescription(rating)
                this[RatingBadgeStyleKey] = style
            }
            .defaultMinSize(
                minWidth = dimensions.minSize.width,
                minHeight = dimensions.minSize.height
            )
            .drawBehind { drawBadge(style, dimensions) }
            .padding(dimensions.padding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = rating?.toString() ?: RatingText.UNRATED_MARK,
            color = style.content,
            fontSize = dimensions.numberStyle.fontSize,
            fontWeight = dimensions.numberStyle.fontWeight,
            modifier = Modifier.alignByBaseline()
        )
        if (rating != null || size == RatingBadgeSize.Large) {
            Text(
                text = RatingText.SUFFIX,
                color = style.content,
                fontSize = dimensions.suffixSize,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

/** Accessibility text for a rating: "Rating 7 of 10" or "Not rated". */
internal fun ratingDescription(rating: Int?): String =
    rating?.let { "Rating $it of ${RatingScale.MAX}" } ?: RatingText.NOT_RATED

/** Shape and colors for [rating], from the theme (single selection point for every badge). */
@Composable
@ReadOnlyComposable
internal fun ratingBadgeStyle(rating: Int?): RatingBadgeStyle {
    if (rating == null) {
        return RatingBadgeStyle(
            band = null,
            shape = RatingBadgeShape.Dashed,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            container = Color.Transparent,
            border = MaterialTheme.colorScheme.outline
        )
    }
    val colors = LocalRatingColors.current
    return when (val band = ratingBand(rating)) {
        RatingBand.LOW -> RatingBadgeStyle(
            band,
            RatingBadgeShape.Outline,
            colors.low,
            Color.Transparent,
            colors.low
        )

        RatingBand.MID -> RatingBadgeStyle(
            band,
            RatingBadgeShape.Filled,
            colors.onMidContainer,
            colors.midContainer,
            colors.midContainer
        )

        RatingBand.HIGH -> RatingBadgeStyle(
            band,
            RatingBadgeShape.Pill,
            colors.onHigh,
            colors.high,
            null
        )
    }
}

private fun DrawScope.drawBadge(style: RatingBadgeStyle, dimensions: BadgeDimensions) {
    val radius = if (style.shape ==
        RatingBadgeShape.Pill
    ) {
        size.height / 2
    } else {
        dimensions.cornerRadius.toPx()
    }
    if (style.container != Color.Transparent) {
        drawRoundRect(color = style.container, cornerRadius = CornerRadius(radius))
    }
    val border = style.border ?: return
    val stroke = dimensions.borderWidth.toPx()
    val half = stroke / 2
    val dash = if (style.shape == RatingBadgeShape.Dashed) {
        PathEffect.dashPathEffect(floatArrayOf(DashOn.toPx(), DashOff.toPx()))
    } else {
        null
    }
    drawRoundRect(
        color = border,
        topLeft = Offset(half, half),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius - half),
        style = Stroke(width = stroke, pathEffect = dash)
    )
}

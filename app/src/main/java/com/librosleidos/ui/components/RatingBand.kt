package com.librosleidos.ui.components

import androidx.compose.ui.graphics.Color
import com.librosleidos.ui.theme.RatingColors

/** The 1–10 rating scale and its band edges. */
internal object RatingScale {
    const val MIN = 1
    const val MAX = 10
    const val LOW_MAX = 4
    const val MID_MAX = 7
}

/**
 * Presentation-only rating band (design D8). The band picks a badge shape and
 * color; it is never shown or announced by name (spec rating-scale: "Bands
 * MUST have no names anywhere in the UI or in accessibility text").
 */
internal enum class RatingBand(val range: IntRange) {
    LOW(RatingScale.MIN..RatingScale.LOW_MAX),
    MID(RatingScale.LOW_MAX + 1..RatingScale.MID_MAX),
    HIGH(RatingScale.MID_MAX + 1..RatingScale.MAX)
}

/** The band of a rating [value] in 1..10; anything else is a programming error. */
internal fun ratingBand(value: Int): RatingBand {
    require(value in RatingScale.MIN..RatingScale.MAX) {
        "Rating must be in ${RatingScale.MIN}..${RatingScale.MAX}, was $value"
    }
    return RatingBand.entries.first { value in it.range }
}

/** The band's line color: slider track, thumb and range label. */
internal fun RatingColors.lineColor(band: RatingBand): Color = when (band) {
    RatingBand.LOW -> low
    RatingBand.MID -> mid
    RatingBand.HIGH -> high
}

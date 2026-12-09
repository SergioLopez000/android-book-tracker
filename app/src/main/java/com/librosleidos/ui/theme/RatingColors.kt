package com.librosleidos.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Rating band colors (design D9, spec app-theme "Rating Band Colors").
 *
 * - [low]: 1–4 number, outline, slider track and thumb.
 * - [midContainer] / [onMidContainer]: 5–7 badge fill and its number.
 * - [mid]: 5–7 line (slider track, thumb, chip border).
 * - [high] / [onHigh]: 8–10 fill, slider track and thumb, and its number.
 *
 * The unrated badge uses the color scheme's `outline` and
 * `onSurfaceVariant`, not a band color.
 */
@Immutable
data class RatingColors(
    val low: Color,
    val midContainer: Color,
    val onMidContainer: Color,
    val mid: Color,
    val high: Color,
    val onHigh: Color
)

/** The dark-theme band tokens from `Color.kt`. */
val DarkRatingColors = RatingColors(
    low = BandLow,
    midContainer = BandMidContainer,
    onMidContainer = OnBandMidContainer,
    mid = BandMid,
    high = BandHigh,
    onHigh = OnBandHigh
)

/**
 * Band colors for the current composition. [RinconDeLecturaTheme] provides
 * [DarkRatingColors]; the default is the same value, so a composable rendered
 * outside the theme still gets the dark tokens.
 *
 * A theme-level local by design (D9), like [androidx.compose.material3.MaterialTheme]'s
 * own color scheme, so the compose-lints rule against new locals is waived here only.
 */
@Suppress("ComposeCompositionLocalUsage")
val LocalRatingColors = staticCompositionLocalOf { DarkRatingColors }

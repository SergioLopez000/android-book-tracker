package com.librosleidos.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

/*
 * Task 1.1 (design "app-theme", D12): dark-only Material3 color scheme.
 * Scaffold — plain constant/palette definition, no branching logic.
 * TDD-exempt, same rule as the rest of Phase 1.
 */

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650A4)
val PurpleGrey40 = Color(0xFF625B71)
val Pink40 = Color(0xFF7D5260)

/*
 * Rating band tokens (rating-scale change, design D9; spec app-theme "Rating
 * Band Colors"). The M3 dark scheme has no success or info role, so the bands
 * get their own tones: red reuses the M3 error tone 80. Dark values only (the
 * app is dark-only). Components read them through [LocalRatingColors].
 */
val BandLow = Color(0xFFFFB4AB)
val BandMidContainer = Color(0xFF3D70B2)
val OnBandMidContainer = Color(0xFFFFFFFF)
val BandMid = Color(0xFF9ECAFF)
val BandHigh = Color(0xFF8FD69A)
val OnBandHigh = Color(0xFF00391A)

val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

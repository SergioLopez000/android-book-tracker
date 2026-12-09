package com.librosleidos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Task 1.1 (design D9). Spec: app-theme "Rating Band Colors" — scenarios
 * "Band colors from the theme" and "Contrast".
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RatingColorsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val background = Color(0xFF141218)
    private val surfaceContainer = Color(0xFF211F26)

    @Test
    fun insideTheme_exposesDarkBandTokensAndNeutralRoles() {
        var colors: RatingColors? = null
        var outline: Color? = null
        var onSurfaceVariant: Color? = null
        composeTestRule.setContent {
            RinconDeLecturaTheme {
                colors = LocalRatingColors.current
                outline = MaterialTheme.colorScheme.outline
                onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
            }
        }
        composeTestRule.waitForIdle()

        val tokens = requireNotNull(colors)
        assertEquals(Color(0xFFFFB4AB), tokens.low)
        assertEquals(Color(0xFF3D70B2), tokens.midContainer)
        assertEquals(Color(0xFFFFFFFF), tokens.onMidContainer)
        assertEquals(Color(0xFF9ECAFF), tokens.mid)
        assertEquals(Color(0xFF8FD69A), tokens.high)
        assertEquals(Color(0xFF00391A), tokens.onHigh)
        // Unrated badge roles (dashed border, "—").
        assertEquals(Color(0xFF938F99), outline)
        assertEquals(Color(0xFFCAC4D0), onSurfaceVariant)
    }

    @Test
    fun outsideTheme_fallsBackToTheDarkDefaults() {
        var colors: RatingColors? = null
        composeTestRule.setContent {
            colors = LocalRatingColors.current
        }
        composeTestRule.waitForIdle()

        assertEquals(DarkRatingColors, colors)
    }

    @Test
    fun textOnBandFills_meetsTextContrast() {
        assertContrastAtLeast(4.5, DarkRatingColors.onMidContainer, DarkRatingColors.midContainer)
        assertContrastAtLeast(4.5, DarkRatingColors.onHigh, DarkRatingColors.high)
    }

    @Test
    fun bandLineColors_meetTextContrastOnBothBackgrounds() {
        listOf(DarkRatingColors.low, DarkRatingColors.mid, DarkRatingColors.high).forEach { line ->
            assertContrastAtLeast(4.5, line, background)
            assertContrastAtLeast(4.5, line, surfaceContainer)
        }
    }

    @Test
    fun midFill_meetsNonTextContrastOnBothBackgrounds() {
        assertContrastAtLeast(3.0, DarkRatingColors.midContainer, background)
        assertContrastAtLeast(3.0, DarkRatingColors.midContainer, surfaceContainer)
    }

    private fun assertContrastAtLeast(minimum: Double, foreground: Color, back: Color) {
        val ratio = contrastRatio(foreground, back)
        assertTrue("contrast $ratio < $minimum for $foreground on $back", ratio >= minimum)
    }

    /** WCAG 2.x contrast ratio from relative luminance. */
    private fun contrastRatio(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }
}

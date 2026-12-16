package com.librosleidos.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.librosleidos.ui.CoilTestRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Metadata-proxy task 9.2 (D16): an allowed URL goes through Coil, anything else is a placeholder with no request. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class MoviePosterImageTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val coilTestRule = CoilTestRule()

    private fun show(url: String?) = composeTestRule.setContent {
        MoviePosterImage(
            posterUrl = url,
            contentDescription = "Alien poster",
            modifier = Modifier.testTag("poster")
        )
    }

    @Test
    fun allowedUrl_loadsThroughCoil() {
        show("https://image.tmdb.org/t/p/w185/abc.jpg")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription("Alien poster").assertExists()
        assertEquals(1, coilTestRule.requestCount)
    }

    @Test
    fun disallowedOrMissingUrls_showThePlaceholderAndMakeNoRequest() {
        val urls = listOf(
            null,
            "",
            "http://image.tmdb.org/x.jpg",
            "https://evil.example/x.jpg",
            "https://image.tmdb.org.evil.example/x.jpg"
        )
        composeTestRule.setContent {
            Column {
                urls.forEachIndexed { i, url ->
                    MoviePosterImage(
                        posterUrl = url,
                        contentDescription = "Alien poster",
                        modifier = Modifier.testTag("poster$i")
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        urls.indices.forEach { composeTestRule.onNodeWithTag("poster$it").assertExists() }
        composeTestRule.onNodeWithContentDescription("Alien poster").assertDoesNotExist()
        assertEquals(0, coilTestRule.requestCount)
    }
}

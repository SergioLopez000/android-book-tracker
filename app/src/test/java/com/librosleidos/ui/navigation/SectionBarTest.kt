package com.librosleidos.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Task 9.1. Spec: section-navigation "Bottom Navigation Bar" and "Section Navigation Accessibility". */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SectionBarTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val selections = mutableListOf<Section>()

    private fun show(selected: Section) {
        composeTestRule.setContent {
            SectionBar(selected = selected, onSelect = { selections += it })
        }
    }

    @Test
    fun threeItemsInOrderWithTheirLabelsAndTags() {
        assertEquals(listOf("Books", "Movies", "Lists"), Section.entries.map { it.label })
        assertEquals(
            listOf("section_nav_books", "section_nav_movies", "section_nav_lists"),
            Section.entries.map { it.tag }
        )
        assertEquals(listOf("list", "movies", "lists"), Section.entries.map { it.route })
        show(Section.BOOKS)
        Section.entries.forEach {
            composeTestRule.onNodeWithTag(it.tag, useUnmergedTree = false).assertExists()
        }
    }

    @Test
    fun onlyTheSelectedItemIsSelectedAndAllAreTabs() {
        show(Section.MOVIES)
        composeTestRule.onNodeWithTag("section_nav_movies").assertIsSelected()
        composeTestRule.onNodeWithTag("section_nav_books").assertIsNotSelected()
        composeTestRule.onNodeWithTag("section_nav_lists").assertIsNotSelected()
        Section.entries.forEach {
            composeTestRule.onNodeWithTag(it.tag).assert(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
            )
        }
    }

    @Test
    fun itemsShowTheirLabelHaveDecorativeIconsAndA48dpTarget() {
        show(Section.BOOKS)
        Section.entries.forEach {
            composeTestRule.onNodeWithTag(it.tag).assertHeightIsAtLeast(48.dp)
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        }
    }

    @Test
    fun tappingAnItemReportsItsSection() {
        show(Section.BOOKS)
        composeTestRule.onNodeWithTag("section_nav_lists").performClick()
        assertEquals(listOf(Section.LISTS), selections)
    }
}

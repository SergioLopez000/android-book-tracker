package com.librosleidos.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Tasks 4.1 / 4.2 (design D5, proposal Q7). The second top-bar slot: an action
 * icon shown before the magnifier, hidden while the search is open, with the
 * same owner/lifecycle rules as the search. Spec: library-statistics
 * "Statistics Top-Bar Action". S3, S6.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TopBarActionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class TestOwner(initial: Lifecycle.State) : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = initial }
        override val lifecycle: Lifecycle get() = registry
    }

    private val tags = SearchTags(button = "b", field = "f", closeButton = "c")

    private fun search(isOpen: Boolean) = TopBarSearchSpec(
        owner = "S",
        onOpen = {},
        onQueryChange = {},
        onClose = {},
        tags = tags,
        isOpen = isOpen
    )

    private fun action(owner: Any, onClick: () -> Unit = {}) = TopBarAction(
        owner = owner,
        onClick = onClick,
        tag = "act_$owner",
        label = "Show stats $owner"
    )

    @Composable
    private fun Registered(host: TopBarSearchHost?, owner: TestOwner, action: TopBarAction) {
        CompositionLocalProvider(LocalLifecycleOwner provides owner) {
            RegisterTopBarAction(host = host, action = action)
        }
    }

    @Test
    fun closedSearch_showsTheActionBeforeTheMagnifier() {
        val a = action("A")
        composeTestRule.setContent {
            SearchTopBar(title = "T", spec = search(isOpen = false), action = a)
        }

        composeTestRule.onNodeWithContentDescription("Show stats A").assertIsDisplayed()
        composeTestRule.onNodeWithTag("act_A").assertIsDisplayed()
        val actionLeft = composeTestRule.onNodeWithTag("act_A").getUnclippedBoundsInRoot().left
        val magnifierLeft = composeTestRule.onNodeWithTag("b").getUnclippedBoundsInRoot().left
        assertTrue(actionLeft < magnifierLeft)
    }

    @Test
    fun clickingTheAction_invokesItsCallback() {
        var clicks = 0
        composeTestRule.setContent {
            SearchTopBar(
                title = "T",
                spec = search(isOpen = false),
                action = action("A") { clicks++ }
            )
        }

        composeTestRule.onNodeWithTag("act_A").performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun openSearch_hidesTheAction_andShowsOnlyClose() {
        composeTestRule.setContent {
            SearchTopBar(title = "T", spec = search(isOpen = true), action = action("A"))
        }

        composeTestRule.onNodeWithTag("act_A").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Show stats A").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Close search").assertIsDisplayed()
    }

    @Test
    fun withoutAnAction_theBarIsAsBefore() {
        composeTestRule.setContent {
            SearchTopBar(title = "T", spec = search(isOpen = false), action = null)
        }

        composeTestRule.onNodeWithTag("b").assertIsDisplayed()
        composeTestRule.onNodeWithTag("act_A").assertDoesNotExist()
    }

    @Test
    fun actionWithoutSearch_isShownAlone() {
        composeTestRule.setContent { SearchTopBar(title = "T", spec = null, action = action("A")) }

        composeTestRule.onNodeWithTag("act_A").assertIsDisplayed()
    }

    @Test
    fun registers_onlyOnceResumed_andClearsOnPause() {
        val host = TopBarSearchHost()
        val owner = TestOwner(Lifecycle.State.STARTED)
        val a = action("A")
        composeTestRule.setContent { Registered(host, owner, a) }
        composeTestRule.waitForIdle()
        assertNull(host.action)

        composeTestRule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        composeTestRule.runOnIdle { assertSame(a, host.action) }

        composeTestRule.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        composeTestRule.runOnIdle { assertNull(host.action) }
    }

    @Test
    fun aLateDisposeOfTheLeavingScreen_keepsTheNextScreensAction() {
        val host = TopBarSearchHost()
        val ownerA = TestOwner(Lifecycle.State.RESUMED)
        val ownerB = TestOwner(Lifecycle.State.STARTED)
        val a = action("A")
        val b = action("B")
        var showA by mutableStateOf(true)
        composeTestRule.setContent {
            Column {
                if (showA) Registered(host, ownerA, a)
                Registered(host, ownerB, b)
            }
        }
        composeTestRule.runOnIdle { assertSame(a, host.action) }

        composeTestRule.runOnIdle { ownerB.registry.currentState = Lifecycle.State.RESUMED }
        composeTestRule.runOnIdle { assertSame(b, host.action) }

        composeTestRule.runOnIdle { ownerA.registry.currentState = Lifecycle.State.STARTED }
        composeTestRule.runOnIdle { showA = false }
        composeTestRule.runOnIdle { assertSame(b, host.action) }
    }

    @Test
    fun twoOwnersAlternating_eachPlacesAndReleasesItsOwn() {
        val host = TopBarSearchHost()
        val ownerA = TestOwner(Lifecycle.State.RESUMED)
        val ownerB = TestOwner(Lifecycle.State.STARTED)
        val a = action("A")
        val b = action("B")
        composeTestRule.setContent {
            Column {
                Registered(host, ownerA, a)
                Registered(host, ownerB, b)
            }
        }
        composeTestRule.runOnIdle { assertSame(a, host.action) }

        composeTestRule.runOnIdle { ownerA.registry.currentState = Lifecycle.State.STARTED }
        composeTestRule.runOnIdle { assertNull(host.action) }
        composeTestRule.runOnIdle { ownerB.registry.currentState = Lifecycle.State.RESUMED }
        composeTestRule.runOnIdle { assertSame(b, host.action) }

        composeTestRule.runOnIdle { ownerB.registry.currentState = Lifecycle.State.STARTED }
        composeTestRule.runOnIdle { ownerA.registry.currentState = Lifecycle.State.RESUMED }
        composeTestRule.runOnIdle { assertSame(a, host.action) }
    }

    @Test
    fun disposing_theRegisteredScreen_clearsTheSlot() {
        val host = TopBarSearchHost()
        val owner = TestOwner(Lifecycle.State.RESUMED)
        var show by mutableStateOf(true)
        composeTestRule.setContent { if (show) Registered(host, owner, action("A")) }
        composeTestRule.runOnIdle { assertSame("A", host.action?.owner) }

        composeTestRule.runOnIdle { show = false }

        composeTestRule.runOnIdle { assertNull(host.action) }
    }

    @Test
    fun withoutAHost_registrationIsANoOp() {
        val owner = TestOwner(Lifecycle.State.RESUMED)
        composeTestRule.setContent { Registered(null, owner, action("A")) }

        composeTestRule.runOnIdle { assertEquals(0, owner.registry.observerCount) }
    }
}

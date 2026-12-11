package com.librosleidos.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Tasks 2.1.1 / 2.1.2 (design D5). The top-bar slot: a destination's search is
 * shown only while its lifecycle is RESUMED, and a leaving destination never
 * clears the next one's registration. Spec: book-search "Top-Bar Search
 * Field" (Open the search, Other screens unchanged). S2.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TopBarSearchTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class TestOwner(initial: Lifecycle.State) : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = initial }
        override val lifecycle: Lifecycle get() = registry
    }

    private val tags = SearchTags(button = "b", field = "f", closeButton = "c")

    private fun spec(owner: Any, query: String = "", isOpen: Boolean = false) = TopBarSearchSpec(
        owner = owner,
        onOpen = {},
        onQueryChange = {},
        onClose = {},
        tags = tags,
        isOpen = isOpen,
        query = query
    )

    /** One destination: [owner] plays its nav back-stack entry. */
    @Composable
    private fun Registered(host: TopBarSearchHost?, owner: TestOwner, spec: TopBarSearchSpec) {
        CompositionLocalProvider(LocalLifecycleOwner provides owner) {
            RegisterTopBarSearch(host = host, spec = spec)
        }
    }

    @Test
    fun registers_onlyOnceResumed_andClearsOnPause() {
        val host = TopBarSearchHost()
        val owner = TestOwner(Lifecycle.State.STARTED)
        val a = spec(owner = "A")
        composeTestRule.setContent { Registered(host, owner, a) }
        composeTestRule.waitForIdle()
        assertNull(host.current)

        composeTestRule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        composeTestRule.runOnIdle { assertSame(a, host.current) }

        composeTestRule.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        composeTestRule.runOnIdle { assertNull(host.current) }
    }

    @Test
    fun whileResumed_aNewSpecRefreshesTheRegistration() {
        val host = TopBarSearchHost()
        val owner = TestOwner(Lifecycle.State.RESUMED)
        var query by mutableStateOf("")
        composeTestRule.setContent {
            Registered(host, owner, spec(owner = "A", query = query, isOpen = true))
        }
        composeTestRule.runOnIdle { query = "ray" }

        composeTestRule.runOnIdle { assertEquals("ray", host.current?.query) }
    }

    @Test
    fun aLateDisposeOfTheLeavingScreen_keepsTheNextScreensRegistration() {
        val host = TopBarSearchHost()
        val ownerA = TestOwner(Lifecycle.State.RESUMED)
        val ownerB = TestOwner(Lifecycle.State.STARTED)
        val a = spec(owner = "A")
        val b = spec(owner = "B")
        var showA by mutableStateOf(true)
        composeTestRule.setContent {
            Column {
                if (showA) Registered(host, ownerA, a)
                Registered(host, ownerB, b)
            }
        }
        composeTestRule.runOnIdle { assertSame(a, host.current) }

        // Nav crossfade: B resumes while A is still composed.
        composeTestRule.runOnIdle { ownerB.registry.currentState = Lifecycle.State.RESUMED }
        composeTestRule.runOnIdle { assertSame(b, host.current) }

        // A pauses and disposes after B took the slot: B stays registered.
        composeTestRule.runOnIdle { ownerA.registry.currentState = Lifecycle.State.STARTED }
        composeTestRule.runOnIdle { showA = false }
        composeTestRule.runOnIdle { assertSame(b, host.current) }
    }

    @Test
    fun disposing_theRegisteredScreen_clearsTheSlot() {
        val host = TopBarSearchHost()
        val owner = TestOwner(Lifecycle.State.RESUMED)
        var show by mutableStateOf(true)
        composeTestRule.setContent {
            if (show) Registered(host, owner, spec(owner = "A"))
        }
        composeTestRule.runOnIdle { assertNotNull(host.current) }

        composeTestRule.runOnIdle { show = false }

        composeTestRule.runOnIdle { assertNull(host.current) }
    }

    @Test
    fun withoutAHost_registrationIsANoOp() {
        val owner = TestOwner(Lifecycle.State.RESUMED)
        composeTestRule.setContent { Registered(null, owner, spec(owner = "A")) }

        composeTestRule.runOnIdle { assertEquals(0, owner.registry.observerCount) }
    }

    @Test
    fun aScaffoldBar_showsTheMagnifierOnlyWhileAScreenIsRegistered() {
        val host = TopBarSearchHost()
        val owner = TestOwner(Lifecycle.State.RESUMED)
        var show by mutableStateOf(false)
        composeTestRule.setContent {
            Scaffold(topBar = { SearchTopBar(title = "Title", spec = host.current) }) { padding ->
                Box(modifier = Modifier.padding(padding)) {
                    if (show) Registered(host, owner, spec(owner = "A"))
                }
            }
        }
        composeTestRule.onNodeWithText("Title").assertExists()
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()

        composeTestRule.runOnIdle { show = true }
        composeTestRule.onNodeWithContentDescription("Search books").assertExists()

        composeTestRule.runOnIdle { show = false }
        composeTestRule.onNodeWithContentDescription("Search books").assertDoesNotExist()
        composeTestRule.onNodeWithText("Title").assertExists()
    }

    /** Slice 7 task 7.1 (design D12): one destination's top-bar title. */
    @Composable
    private fun Titled(host: TopBarSearchHost?, owner: TestOwner, key: Any, title: String) {
        CompositionLocalProvider(LocalLifecycleOwner provides owner) {
            RegisterTopBarTitle(host = host, owner = key, title = title)
        }
    }

    @Test
    fun title_showsOnlyWhileResumed_andClearsOnPause() {
        val host = TopBarSearchHost()
        val owner = TestOwner(Lifecycle.State.STARTED)
        composeTestRule.setContent { Titled(host, owner, "M", "My movies") }
        composeTestRule.waitForIdle()
        assertNull(host.title)

        composeTestRule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        composeTestRule.runOnIdle { assertEquals("My movies", host.title) }

        composeTestRule.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        composeTestRule.runOnIdle { assertNull(host.title) }
    }

    @Test
    fun title_aNewValueWhileResumedRefreshesIt() {
        val host = TopBarSearchHost()
        val owner = TestOwner(Lifecycle.State.RESUMED)
        var title by mutableStateOf("My books")
        composeTestRule.setContent { Titled(host, owner, "B", title) }
        composeTestRule.runOnIdle { title = "My movies" }

        composeTestRule.runOnIdle { assertEquals("My movies", host.title) }
    }

    @Test
    fun title_aLateDisposeOfTheLeavingScreen_keepsTheNextTitle() {
        val host = TopBarSearchHost()
        val ownerA = TestOwner(Lifecycle.State.RESUMED)
        val ownerB = TestOwner(Lifecycle.State.STARTED)
        var showA by mutableStateOf(true)
        composeTestRule.setContent {
            Column {
                if (showA) Titled(host, ownerA, "A", "My books")
                Titled(host, ownerB, "B", "My movies")
            }
        }
        composeTestRule.runOnIdle { assertEquals("My books", host.title) }

        composeTestRule.runOnIdle { ownerB.registry.currentState = Lifecycle.State.RESUMED }
        composeTestRule.runOnIdle { ownerA.registry.currentState = Lifecycle.State.STARTED }
        composeTestRule.runOnIdle { showA = false }

        composeTestRule.runOnIdle { assertEquals("My movies", host.title) }
    }

    @Test
    fun title_withoutAHost_isANoOp() {
        val owner = TestOwner(Lifecycle.State.RESUMED)
        composeTestRule.setContent { Titled(null, owner, "A", "My books") }

        composeTestRule.runOnIdle { assertEquals(0, owner.registry.observerCount) }
    }

    @Test
    fun aScaffoldBar_showsTheRegisteredTitle_elseTheAppName() {
        val host = TopBarSearchHost()
        val owner = TestOwner(Lifecycle.State.RESUMED)
        var show by mutableStateOf(false)
        composeTestRule.setContent {
            Scaffold(
                topBar = { SearchTopBar(title = host.title ?: "App name", spec = host.current) }
            ) { padding ->
                Box(modifier = Modifier.padding(padding)) {
                    if (show) Titled(host, owner, "M", "My movies")
                }
            }
        }
        composeTestRule.onNodeWithText("App name").assertExists()

        composeTestRule.runOnIdle { show = true }
        composeTestRule.onNodeWithText("My movies").assertExists()
        composeTestRule.onNodeWithText("App name").assertDoesNotExist()

        composeTestRule.runOnIdle { show = false }
        composeTestRule.onNodeWithText("App name").assertExists()
    }
}

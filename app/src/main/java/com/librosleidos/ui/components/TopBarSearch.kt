package com.librosleidos.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Test tags of one screen's top-bar search (design D5, D11). */
data class SearchTags(val button: String, val field: String, val closeButton: String)

/**
 * What TalkBack announces for a screen's top-bar search (movies-section D12):
 * the magnifier and the field (also its placeholder). Defaults are the book
 * labels; "Close search" is shared.
 */
data class SearchLabels(
    val button: String = "Search books",
    val field: String = "Search by title or author"
)

/**
 * The search a destination places in the activity's top app bar (design D5).
 * [owner] identifies the registering destination; [isOpen] and [query] come
 * from its ViewModel (closed and empty by default), and the callbacks report
 * the user's actions back.
 */
class TopBarSearchSpec(
    val owner: Any,
    val onOpen: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onClose: () -> Unit,
    val tags: SearchTags,
    val isOpen: Boolean = false,
    val query: String = "",
    val labels: SearchLabels = SearchLabels()
)

/**
 * An icon action a destination places in the top bar before the search
 * magnifier (reading-stats D5). [owner] identifies the registering destination;
 * [label] is the icon's accessibility description.
 */
class TopBarAction(val owner: Any, val onClick: () -> Unit, val tag: String, val label: String)

/**
 * The activity-level slot: the search of the resumed destination, if any
 * (design D5). `MainActivity` owns one and passes it explicitly to the routes
 * that offer search (an explicit dependency rather than a `CompositionLocal`,
 * per compose-lints); screen tests pass none.
 */
class TopBarSearchHost {
    var current: TopBarSearchSpec? by mutableStateOf(null)

    /** The resumed destination's action icon, if any (reading-stats D5). */
    var action: TopBarAction? by mutableStateOf(null)

    /** The resumed destination's title, if any; the bar shows the app name otherwise (D12). */
    var title: String? by mutableStateOf(null)
        private set

    private var titleOwner: Any? = null

    internal fun showTitle(owner: Any, title: String) {
        titleOwner = owner
        this.title = title
    }

    internal fun refreshTitle(owner: Any, title: String) {
        if (titleOwner === owner) this.title = title
    }

    internal fun releaseTitle(owner: Any) {
        if (titleOwner === owner) {
            titleOwner = null
            title = null
        }
    }
}

/**
 * Places [spec] in the top bar while the current lifecycle owner (the nav
 * back-stack entry) is RESUMED, and removes it on pause or dispose only when
 * this destination still owns the slot, so a leaving screen never clears the
 * next screen's search during the navigation crossfade (design D5). A no-op
 * without a [host].
 */
@Composable
fun RegisterTopBarSearch(host: TopBarSearchHost?, spec: TopBarSearchSpec) {
    if (host == null) return
    RegisterWhileResumed(
        host = host,
        onResume = { host.current = spec },
        onRelease = { if (host.current?.owner === spec.owner) host.current = null },
        onRefresh = { if (host.current?.owner === spec.owner) host.current = spec }
    )
}

/**
 * Places [action] in the top bar while the current lifecycle owner is RESUMED,
 * with the same owner-checked release as [RegisterTopBarSearch]. A no-op
 * without a [host].
 */
@Composable
fun RegisterTopBarAction(host: TopBarSearchHost?, action: TopBarAction) {
    if (host == null) return
    RegisterWhileResumed(
        host = host,
        onResume = { host.action = action },
        onRelease = { if (host.action?.owner === action.owner) host.action = null },
        onRefresh = { if (host.action?.owner === action.owner) host.action = action }
    )
}

/**
 * Shows [title] in the top bar while the current lifecycle owner is RESUMED,
 * with the same owner-checked release as [RegisterTopBarSearch]: a leaving
 * destination never clears the next one's title (movies-section D12). A
 * no-op without a [host].
 */
@Composable
fun RegisterTopBarTitle(host: TopBarSearchHost?, owner: Any, title: String) {
    if (host == null) return
    RegisterWhileResumed(
        host = host,
        onResume = { host.showTitle(owner, title) },
        onRelease = { host.releaseTitle(owner) },
        onRefresh = { host.refreshTitle(owner, title) }
    )
}

/**
 * The shared lifecycle rule (design D5): [onResume] on ON_RESUME, [onRelease]
 * on ON_PAUSE and on dispose, and [onRefresh] after every composition while
 * RESUMED. The latest lambdas are always used.
 */
@Composable
private fun RegisterWhileResumed(
    host: TopBarSearchHost,
    onResume: () -> Unit,
    onRelease: () -> Unit,
    onRefresh: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestResume by rememberUpdatedState(onResume)
    val latestRelease by rememberUpdatedState(onRelease)
    DisposableEffect(host, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> latestResume()
                Lifecycle.Event.ON_PAUSE -> latestRelease()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            latestRelease()
        }
    }
    SideEffect {
        val resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        if (resumed) onRefresh()
    }
}

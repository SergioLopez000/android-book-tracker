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
    val query: String = ""
)

/**
 * The activity-level slot: the search of the resumed destination, if any
 * (design D5). `MainActivity` owns one and passes it explicitly to the routes
 * that offer search (an explicit dependency rather than a `CompositionLocal`,
 * per compose-lints); screen tests pass none.
 */
class TopBarSearchHost {
    var current: TopBarSearchSpec? by mutableStateOf(null)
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val latest by rememberUpdatedState(spec)
    DisposableEffect(host, lifecycleOwner) {
        fun releaseIfOwner() {
            if (host.current?.owner === latest.owner) host.current = null
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> host.current = latest
                Lifecycle.Event.ON_PAUSE -> releaseIfOwner()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            releaseIfOwner()
        }
    }
    SideEffect {
        val resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        if (resumed && host.current?.owner === spec.owner) host.current = spec
    }
}

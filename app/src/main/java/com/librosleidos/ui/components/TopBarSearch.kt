package com.librosleidos.ui.components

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

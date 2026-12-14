package com.librosleidos.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The three top-level sections of the signed-in app (movies-section design D11).
 * [route] is the NavHost destination, [tag] the stable test tag of the bar item.
 */
enum class Section(
    val route: String,
    val label: String,
    val tag: String,
    internal val icon: ImageVector
) {
    BOOKS("list", "Books", "section_nav_books", BookIcon),
    MOVIES("movies", "Movies", "section_nav_movies", MovieIcon),
    LISTS("lists", "Lists", "section_nav_lists", PeopleIcon);

    companion object {
        /** The section whose destination is [route], or null on any other screen. */
        fun fromRoute(route: String?): Section? = entries.firstOrNull { it.route == route }
    }
}

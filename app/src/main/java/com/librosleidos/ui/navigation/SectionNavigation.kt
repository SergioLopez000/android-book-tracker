package com.librosleidos.ui.navigation

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/**
 * Material 3 bottom bar with Books, Movies and Lists (chosen design
 * `design/movies-sections/01-bottom-nav.html`). Each item is one tab announced
 * with its label and selected state; the icons are decorative.
 */
@Composable
fun SectionBar(selected: Section, onSelect: (Section) -> Unit, modifier: Modifier = Modifier) {
    NavigationBar(modifier = modifier) {
        Section.entries.forEach { section ->
            NavigationBarItem(
                selected = section == selected,
                onClick = { onSelect(section) },
                icon = { Icon(imageVector = section.icon, contentDescription = null) },
                label = { Text(section.label) },
                modifier = Modifier.testTag(section.tag)
            )
        }
    }
}

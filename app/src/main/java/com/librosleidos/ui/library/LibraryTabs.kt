package com.librosleidos.ui.library

import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.librosleidos.domain.model.EntryStatus

/** The tab order: the finished tab first, then the wishlist (S7). */
private val TabOrder = listOf(EntryStatus.FINISHED, EntryStatus.WISHLIST)

/**
 * The library tabs, fixed between the top bar and the scrolling list
 * (want-to-read D10): "Read" / "Want to read" for books. Each `Tab` announces
 * its label, the tab role and its selected state, and carries
 * [LibraryTags.tab] (D13).
 */
@Composable
fun LibraryTabs(
    selected: EntryStatus,
    onSelected: (EntryStatus) -> Unit,
    labels: LibraryTabLabels,
    tags: LibraryTags,
    modifier: Modifier = Modifier
) {
    PrimaryTabRow(selectedTabIndex = TabOrder.indexOf(selected), modifier = modifier) {
        TabOrder.forEach { status ->
            Tab(
                selected = status == selected,
                onClick = { onSelected(status) },
                text = {
                    Text(
                        text = when (status) {
                            EntryStatus.FINISHED -> labels.finished
                            EntryStatus.WISHLIST -> labels.wishlist
                        }
                    )
                },
                modifier = Modifier.testTag(tags.tab(status))
            )
        }
    }
}

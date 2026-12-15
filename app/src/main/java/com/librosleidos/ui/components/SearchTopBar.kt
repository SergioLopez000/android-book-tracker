package com.librosleidos.ui.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction

/**
 * The activity's top app bar (design D7, D12). Without a [spec] it shows only
 * [title]. A closed spec adds the magnifier ("Search books" by default); an
 * open one replaces the title with a focused single-line field and a "Close
 * search" action. An [action] shows before the magnifier while the search is
 * closed (hidden while it is open). Stateless: [TopBarSearchSpec] owns the open state and the
 * query; its [SearchLabels] name the magnifier and the field (movies D12).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchTopBar(
    title: String,
    spec: TopBarSearchSpec?,
    modifier: Modifier = Modifier,
    action: TopBarAction? = null
) {
    TopAppBar(
        modifier = modifier,
        title = {
            if (spec?.isOpen == true) SearchField(spec) else Text(title)
        },
        actions = {
            if (action != null && spec?.isOpen != true) {
                IconButton(onClick = action.onClick, modifier = Modifier.testTag(action.tag)) {
                    Icon(StatsIcon, contentDescription = action.label)
                }
            }
            when {
                spec == null -> Unit

                spec.isOpen -> IconButton(
                    onClick = spec.onClose,
                    modifier = Modifier.testTag(spec.tags.closeButton)
                ) {
                    Icon(CloseIcon, contentDescription = "Close search")
                }

                else -> IconButton(
                    onClick = spec.onOpen,
                    modifier = Modifier.testTag(spec.tags.button)
                ) {
                    Icon(SearchIcon, contentDescription = spec.labels.button)
                }
            }
        }
    )
}

/** Focused on open; the keyboard's search action only hides the keyboard (D7). */
@Composable
private fun SearchField(spec: TopBarSearchSpec) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val label = spec.labels.field
    TextField(
        value = spec.query,
        onValueChange = spec.onQueryChange,
        singleLine = true,
        placeholder = { Text(label) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent
        ),
        modifier = Modifier
            .focusRequester(focusRequester)
            .testTag(spec.tags.field)
            .semantics { contentDescription = label }
    )
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

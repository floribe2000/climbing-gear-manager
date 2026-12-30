package com.floribe2000.climbinggear.client.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner

private val listWidth = 400.dp

/** Below this the details would be too narrow next to the list. */
private val minWidthForBoth = 760.dp

/**
 * A main page. If there is enough space, a touched entry appears next to the list instead of on a page of its own.
 *
 * @param onOpen opens the page of an entry. Only used if there is not enough space.
 * @param hint shown next to the list as long as nothing is selected
 * @param details an entry next to the list. `close` has to be called if it does not exist any more.
 * @param list `selected` is null if there is no space for the details
 */
@Composable
fun ListWithDetails(
    onOpen: (id: String) -> Unit,
    hint: String,
    details: @Composable (id: String, close: () -> Unit) -> Unit,
    list: @Composable (selected: String?, open: (id: String) -> Unit) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val hasSpace = maxWidth >= minWidthForBoth
        Row(Modifier.fillMaxSize()) {
            // The list stays at the same place in the code, so that it keeps its position when the window changes.
            val listInsets = if (hasSpace) sideOfSystemBars(WindowInsetsSides.End) else WindowInsets(0)
            Box((if (hasSpace) Modifier.width(listWidth) else Modifier.weight(1f)).consumeWindowInsets(listInsets)) {
                list(selected.takeIf { hasSpace }) { id -> if (hasSpace) selected = id else onOpen(id) }
            }
            if (hasSpace) {
                VerticalDivider()
                Box(Modifier.weight(1f).consumeWindowInsets(sideOfSystemBars(WindowInsetsSides.Start))) {
                    when (val id = selected) {
                        null -> Hint(hint)
                        else -> key(id) { WithViewModels { details(id) { selected = null } } }
                    }
                }
            }
        }
    }
}

@Composable
private fun sideOfSystemBars(side: WindowInsetsSides) = WindowInsets.systemBars.only(side)

@Composable
private fun Hint(text: String) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Message(text) }

/** The view models inside end together with the content, and not only when the user leaves the page. */
@Composable
private fun WithViewModels(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner(), content = content)

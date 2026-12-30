package com.floribe2000.climbinggear.client.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_loading
import org.jetbrains.compose.resources.stringResource

@Composable
fun Loading() {
    Column(
        Modifier.fillMaxWidth().padding(48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(stringResource(Res.string.core_loading))
    }
}

/** Shown instead of a list. */
@Composable
fun Message(text: String) {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center)
    }
}

/**
 * A list that can be pulled down to synchronise.
 *
 * @param isLoading nothing can be shown yet, so the [content] should be [Loading]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshableList(
    isLoading: Boolean,
    isSyncing: Boolean,
    onRefresh: () -> Unit,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = isSyncing && !isLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        // Everything is in the list, because only something scrollable can be pulled. The space at the end keeps the
        // last row visible above the floating button.
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(bottom = 96.dp), content = content)
    }
}

/** @param isSelected the details of the row are visible next to the list */
@Composable
fun rowColors(isSelected: Boolean): ListItemColors =
    if (isSelected) {
        ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    } else {
        ListItemDefaults.colors()
    }

/** Without a selection nothing is announced, because screen readers would call every other row "not selected". */
fun Modifier.markSelected(isSelected: Boolean): Modifier = if (isSelected) semantics { selected = true } else this

package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.BackInterceptor
import com.floribe2000.climbinggear.client.core.ui.ConfirmDialog
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.inventory_discard_action
import com.floribe2000.climbinggear.client.resources.inventory_discard_explanation
import com.floribe2000.climbinggear.client.resources.inventory_discard_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import org.jetbrains.compose.resources.stringResource

/**
 * The frame of an editor: saves, and asks before changes get lost.
 *
 * @param isChanged whether there is something to lose
 * @param problems why the last attempt to save failed. Always visible, because the marked fields may be outside of the
 * visible part.
 * @param isMissing the record to edit does not exist, see [missingText]
 * @param content null while loading or if the record is missing
 */
@Composable
internal fun EditorScreen(
    title: String,
    isChanged: Boolean,
    canSave: Boolean,
    problems: List<String>,
    onSave: () -> Unit,
    onClose: () -> Unit,
    isMissing: Boolean,
    missingText: String,
    content: (@Composable () -> Unit)?,
) {
    var discarding by rememberSaveable { mutableStateOf(false) }
    BackInterceptor(enabled = isChanged) { discarding = true }
    Screen(
        title = title,
        onBack = { if (isChanged) discarding = true else onClose() },
        actions = {
            TextButton(onClick = onSave, enabled = canSave) { Text(stringResource(Res.string.core_save)) }
        },
    ) {
        if (content == null) {
            if (isMissing) Message(missingText) else Loading()
        } else {
            Column(Modifier.fillMaxSize().imePadding()) {
                problems.forEach { EditorProblem(it) }
                content()
            }
        }
    }
    if (discarding) {
        ConfirmDialog(
            title = stringResource(Res.string.inventory_discard_title),
            text = stringResource(Res.string.inventory_discard_explanation),
            confirmLabel = stringResource(Res.string.inventory_discard_action),
            onConfirm = onClose,
            onDismiss = { discarding = false },
        )
    }
}

/** Is also read out by a screen reader when it appears. */
@Composable
private fun EditorProblem(text: String) =
    Text(
        text,
        color = MaterialTheme.colorScheme.error,
        modifier =
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )

/** Waits until [record] exists. Until then [onMissing] is told whether it is missing or may still arrive. */
internal suspend fun <T : Any> SyncEngine.firstOf(
    record: Flow<T?>,
    onMissing: (Boolean) -> Unit,
): T =
    combine(record, state) { found, sync -> found to (found == null && !sync.isFirstSync) }
        .onEach { (_, isMissing) -> onMissing(isMissing) }
        .mapNotNull { (found) -> found }
        .first()

package com.floribe2000.climbinggear.client.core.ui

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
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_discard_action
import com.floribe2000.climbinggear.client.resources.core_discard_explanation
import com.floribe2000.climbinggear.client.resources.core_discard_title
import com.floribe2000.climbinggear.client.resources.core_save
import org.jetbrains.compose.resources.stringResource

/**
 * The frame of an editor: saves, and asks before changes get lost.
 *
 * @param isChanged whether there is something to lose
 * @param problems why the last attempt to save failed. Always visible, because the marked fields may be outside of the
 * visible part.
 * @param saveLabel null for "Save"
 * @param missing says that the record to edit does not exist, null while it may still arrive
 * @param content null while loading or if the record is missing
 */
@Composable
fun EditorScreen(
    title: String,
    isChanged: Boolean,
    canSave: Boolean,
    problems: List<String>,
    onSave: () -> Unit,
    onClose: () -> Unit,
    missing: String? = null,
    saveLabel: String? = null,
    content: (@Composable () -> Unit)?,
) {
    var discarding by rememberSaveable { mutableStateOf(false) }
    BackInterceptor(enabled = isChanged) { discarding = true }
    Screen(
        title = title,
        onBack = { if (isChanged) discarding = true else onClose() },
        actions = {
            TextButton(onClick = onSave, enabled = canSave) { Text(saveLabel ?: stringResource(Res.string.core_save)) }
        },
    ) {
        if (content == null) {
            if (missing == null) Loading() else Message(missing)
        } else {
            Column(Modifier.fillMaxSize().imePadding()) {
                problems.forEach { EditorProblem(it) }
                content()
            }
        }
    }
    if (discarding) {
        ConfirmDialog(
            title = stringResource(Res.string.core_discard_title),
            text = stringResource(Res.string.core_discard_explanation),
            confirmLabel = stringResource(Res.string.core_discard_action),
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

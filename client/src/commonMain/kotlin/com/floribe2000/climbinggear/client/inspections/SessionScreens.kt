package com.floribe2000.climbinggear.client.inspections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.clubs.api.InventorySwitcher
import com.floribe2000.climbinggear.client.clubs.api.OwnerNote
import com.floribe2000.climbinggear.client.core.ui.AddButton
import com.floribe2000.climbinggear.client.core.ui.ConfirmDialog
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.RefreshableList
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.core.ui.formatInstant
import com.floribe2000.climbinggear.client.core.ui.markSelected
import com.floribe2000.climbinggear.client.core.ui.rowColors
import com.floribe2000.climbinggear.client.inventory.api.conditionLabel
import com.floribe2000.climbinggear.client.inventory.api.itemTitle
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_delete
import com.floribe2000.climbinggear.client.resources.ic_check
import com.floribe2000.climbinggear.client.resources.ic_close
import com.floribe2000.climbinggear.client.resources.ic_delete
import com.floribe2000.climbinggear.client.resources.inspections_outcome_count
import com.floribe2000.climbinggear.client.resources.inspections_session_continue
import com.floribe2000.climbinggear.client.resources.inspections_session_delete_explanation
import com.floribe2000.climbinggear.client.resources.inspections_session_delete_title
import com.floribe2000.climbinggear.client.resources.inspections_session_finish
import com.floribe2000.climbinggear.client.resources.inspections_session_finish_explanation
import com.floribe2000.climbinggear.client.resources.inspections_session_finished
import com.floribe2000.climbinggear.client.resources.inspections_session_item_open
import com.floribe2000.climbinggear.client.resources.inspections_session_not_found
import com.floribe2000.climbinggear.client.resources.inspections_session_progress
import com.floribe2000.climbinggear.client.resources.inspections_session_reopen
import com.floribe2000.climbinggear.client.resources.inspections_session_start
import com.floribe2000.climbinggear.client.resources.inspections_session_started
import com.floribe2000.climbinggear.client.resources.inspections_sessions_empty
import com.floribe2000.climbinggear.client.resources.inspections_sessions_finished
import com.floribe2000.climbinggear.client.resources.inspections_sessions_open
import com.floribe2000.climbinggear.client.resources.inspections_sessions_title
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The sessions of the chosen inventory. Those that can be continued come first. */
@Composable
internal fun SessionListScreen(
    selected: String?,
    onOpenSession: (id: String) -> Unit,
    onStart: (clubId: String?) -> Unit,
    actions: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<SessionListViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val owner by viewModel.owner.collectAsStateWithLifecycle()
    val sessions = state.sessions
    val isLoading = sessions == null || (sessions.isEmpty() && state.sync.isFirstSync)
    val title = stringResource(Res.string.inspections_sessions_title)
    Screen(
        title = title,
        onBack = null,
        titleContent = { InventorySwitcher(title) },
        actions = { actions() },
        floatingActionButton = {
            if (state.canAdd) AddButton(stringResource(Res.string.inspections_session_start)) { onStart(owner.clubId) }
        },
    ) {
        RefreshableList(isLoading, state.sync.isSyncing, viewModel::refresh, key(owner) { rememberLazyListState() }) {
            when {
                isLoading -> {
                    item { Loading() }
                }

                sessions.isEmpty() -> {
                    item { Message(stringResource(Res.string.inspections_sessions_empty)) }
                }

                else -> {
                    val (finished, open) = sessions.partition { it.session.finishedAt != null }
                    sessionRows(Res.string.inspections_sessions_open, open, selected, onOpenSession)
                    sessionRows(Res.string.inspections_sessions_finished, finished, selected, onOpenSession)
                }
            }
        }
    }
}

private fun LazyListScope.sessionRows(
    title: StringResource,
    sessions: List<SessionProgress>,
    selected: String?,
    onOpen: (id: String) -> Unit,
) {
    if (sessions.isEmpty()) return
    item(key = title.key) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        )
    }
    items(sessions, key = { it.session.id }) { progress ->
        val session = progress.session
        val isSelected = session.id == selected
        ListItem(
            supportingContent = { Text(formatInstant(session.startedAt) + "\n" + progressText(progress)) },
            modifier = Modifier.clickable { onOpen(session.id) }.markSelected(isSelected),
            colors = rowColors(isSelected),
        ) {
            Text(session.title)
        }
        HorizontalDivider()
    }
}

@Composable
internal fun progressText(progress: SessionProgress): String =
    stringResource(Res.string.inspections_session_progress, progress.done, progress.total)

/**
 * How far a session is and what was found.
 *
 * @param onBack null if the session is shown next to the list
 */
@Composable
internal fun SessionDetailScreen(
    sessionId: String,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
    onCheck: (itemId: String) -> Unit,
    onOpenItem: (itemId: String) -> Unit,
    onOpenInspection: (inspectionId: String) -> Unit,
) {
    val viewModel = koinViewModel<SessionDetailViewModel> { parametersOf(sessionId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var dialog by rememberSaveable { mutableStateOf<SessionDialog?>(null) }
    val progress = state.progress
    Screen(
        title = progress?.session?.title.orEmpty(),
        onBack = onBack,
        actions = {
            if (progress != null) {
                IconButton(onClick = { dialog = SessionDialog.DELETE }, enabled = state.canEdit) {
                    Icon(
                        painterResource(Res.drawable.ic_delete),
                        stringResource(Res.string.inspections_session_delete_title),
                    )
                }
            }
        },
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            when {
                progress != null -> {
                    item {
                        SessionSummary(
                            progress,
                            canEdit = state.canEdit,
                            onCheck = onCheck,
                            onFinish = {
                                if (progress.open ==
                                    0
                                ) {
                                    viewModel.finish()
                                } else {
                                    dialog = SessionDialog.FINISH
                                }
                            },
                            onReopen = viewModel::reopen,
                        )
                    }
                    sessionItems(progress, state.canEdit, onCheck, onOpenItem, onOpenInspection)
                }

                state.isLoading -> {
                    item { Loading() }
                }

                else -> {
                    item { Message(stringResource(Res.string.inspections_session_not_found)) }
                }
            }
        }
    }
    // Deleted on another device. Next to the list there is no way back.
    if (onBack == null && progress == null && !state.isLoading) LaunchedEffect(Unit) { onDeleted() }
    if (progress != null) {
        SessionDialogs(
            dialog,
            progress,
            canConfirm = state.canEdit,
            onDelete = { viewModel.delete(onDeleted) },
            onFinish = viewModel::finish,
            onDismiss = { dialog = null },
        )
    }
}

/** Touching an item leads to its check, or to the item if there is none and it cannot be checked now. */
private fun LazyListScope.sessionItems(
    progress: SessionProgress,
    canEdit: Boolean,
    onCheck: (itemId: String) -> Unit,
    onOpenItem: (itemId: String) -> Unit,
    onOpenInspection: (inspectionId: String) -> Unit,
) = items(progress.items, key = { it.row.item.id }) { item ->
    val id = item.row.item.id
    SessionItemRow(item) {
        when {
            item.inspection != null -> onOpenInspection(item.inspection.id)
            item.isOpen && canEdit && progress.session.finishedAt == null -> onCheck(id)
            else -> onOpenItem(id)
        }
    }
    HorizontalDivider()
}

private enum class SessionDialog { DELETE, FINISH }

@Composable
private fun SessionDialogs(
    dialog: SessionDialog?,
    progress: SessionProgress,
    canConfirm: Boolean,
    onDelete: () -> Unit,
    onFinish: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        SessionDialog.DELETE -> {
            ConfirmDialog(
                title = stringResource(Res.string.inspections_session_delete_title),
                text = stringResource(Res.string.inspections_session_delete_explanation, progress.session.title),
                confirmLabel = stringResource(Res.string.core_delete),
                onConfirm = onDelete,
                onDismiss = onDismiss,
                canConfirm = canConfirm,
            )
        }

        SessionDialog.FINISH -> {
            ConfirmDialog(
                title = stringResource(Res.string.inspections_session_finish),
                text = stringResource(Res.string.inspections_session_finish_explanation, progress.open),
                confirmLabel = stringResource(Res.string.inspections_session_finish),
                onConfirm = onFinish,
                onDismiss = onDismiss,
                canConfirm = canConfirm,
            )
        }

        null -> {
            return
        }
    }
}

@Composable
private fun SessionSummary(
    progress: SessionProgress,
    canEdit: Boolean,
    onCheck: (itemId: String) -> Unit,
    onFinish: () -> Unit,
    onReopen: () -> Unit,
) {
    val session = progress.session
    val next = progress.nextOpen()
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OwnerNote(session.owner)
        Text(stringResource(Res.string.inspections_session_started, formatInstant(session.startedAt)))
        session.finishedAt?.let {
            Text(stringResource(Res.string.inspections_session_finished, formatInstant(it)))
        }
        session.notes?.let { Text(it) }
        Text(progressText(progress), style = MaterialTheme.typography.titleMedium)
        if (progress.total > 0) {
            LinearProgressIndicator(
                progress = { progress.done.toFloat() / progress.total },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ResultCounts(progress.outcomes)
        if (session.finishedAt != null) {
            OutlinedButton(onClick = onReopen, enabled = canEdit, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.inspections_session_reopen))
            }
        } else {
            if (next != null) {
                Button(onClick = { onCheck(next) }, enabled = canEdit, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.inspections_session_continue))
                }
                OutlinedButton(onClick = onFinish, enabled = canEdit, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.inspections_session_finish))
                }
            } else {
                Button(onClick = onFinish, enabled = canEdit, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.inspections_session_finish))
                }
            }
        }
    }
}

/** How many items passed, failed and so on. */
@Composable
private fun ResultCounts(outcomes: Map<InspectionOutcome, Int>) =
    outcomes.forEach { (outcome, count) ->
        Text(
            stringResource(Res.string.inspections_outcome_count, outcomeLabel(outcome), count),
            color = if (outcome.isBad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }

@Composable
private fun SessionItemRow(
    item: SessionItem,
    onClick: () -> Unit,
) {
    val outcome = item.inspection?.outcome
    ListItem(
        overlineContent = {
            Text(item.row.item.tagId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        },
        supportingContent = {
            Text(
                when {
                    outcome != null -> outcomeLabel(outcome)
                    item.isOpen -> stringResource(Res.string.inspections_session_item_open)
                    else -> conditionLabel(item.row.item.condition)
                },
                color =
                    if (outcome?.isBad == true) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        },
        trailingContent = {
            if (outcome != null) {
                val icon = if (outcome.passes) Res.drawable.ic_check else Res.drawable.ic_close
                Icon(painterResource(icon), contentDescription = null)
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(itemTitle(item.row.item))
    }
}

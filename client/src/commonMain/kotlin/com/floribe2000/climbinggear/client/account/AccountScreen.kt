package com.floribe2000.climbinggear.client.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.core.ui.ConfirmDialog
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.core.ui.formatInstant
import com.floribe2000.climbinggear.client.export.api.ExportSection
import com.floribe2000.climbinggear.client.reminders.api.ReminderSection
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_app_version
import com.floribe2000.climbinggear.client.resources.account_dismiss_rejected
import com.floribe2000.climbinggear.client.resources.account_logout
import com.floribe2000.climbinggear.client.resources.account_logout_pending
import com.floribe2000.climbinggear.client.resources.account_logout_pending_web
import com.floribe2000.climbinggear.client.resources.account_manage_clubs
import com.floribe2000.climbinggear.client.resources.account_manage_materials
import com.floribe2000.climbinggear.client.resources.account_manage_questions
import com.floribe2000.climbinggear.client.resources.account_never_synced
import com.floribe2000.climbinggear.client.resources.account_pending_changes
import com.floribe2000.climbinggear.client.resources.account_reason_exists
import com.floribe2000.climbinggear.client.resources.account_reason_forbidden
import com.floribe2000.climbinggear.client.resources.account_reason_invalid
import com.floribe2000.climbinggear.client.resources.account_reason_not_found
import com.floribe2000.climbinggear.client.resources.account_reason_unknown
import com.floribe2000.climbinggear.client.resources.account_rejected_inspection
import com.floribe2000.climbinggear.client.resources.account_rejected_item
import com.floribe2000.climbinggear.client.resources.account_rejected_kit
import com.floribe2000.climbinggear.client.resources.account_rejected_other
import com.floribe2000.climbinggear.client.resources.account_rejected_settings
import com.floribe2000.climbinggear.client.resources.account_rejected_title
import com.floribe2000.climbinggear.client.resources.account_signed_in_as
import com.floribe2000.climbinggear.client.resources.account_sync_now
import com.floribe2000.climbinggear.client.resources.account_sync_title
import com.floribe2000.climbinggear.client.resources.account_synced_at
import com.floribe2000.climbinggear.client.resources.account_syncing
import com.floribe2000.climbinggear.client.resources.account_title
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.sync.RejectionReason
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Who is signed in and how the synchronisation is doing. */
@Composable
internal fun AccountScreen(
    appVersion: String,
    onBack: () -> Unit,
    onManageClubs: () -> Unit,
    onManageMaterials: () -> Unit,
    onManageQuestions: () -> Unit,
) {
    val viewModel = koinViewModel<AccountViewModel>()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val sync by viewModel.sync.collectAsStateWithLifecycle()
    val rejected by viewModel.rejectedChanges.collectAsStateWithLifecycle()
    var signingOut by rememberSaveable { mutableStateOf(false) }
    Screen(title = stringResource(Res.string.account_title), onBack = onBack) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text(stringResource(Res.string.account_signed_in_as), style = MaterialTheme.typography.labelMedium)
                Text(viewModel.user.username, style = MaterialTheme.typography.titleLarge)
            }
            HorizontalDivider()
            SyncSection(sync, onSyncNow = viewModel::syncNow)
            if (rejected.isNotEmpty()) RejectedChanges(rejected, onDismiss = viewModel::dismissRejectedChanges)
            HorizontalDivider()
            SettingsSection()
            ReminderSection()
            HorizontalDivider()
            ExportSection()
            HorizontalDivider()
            if (isAdmin) {
                OutlinedButton(onClick = onManageClubs) { Text(stringResource(Res.string.account_manage_clubs)) }
                OutlinedButton(onClick = onManageMaterials) {
                    Text(stringResource(Res.string.account_manage_materials))
                }
                OutlinedButton(onClick = onManageQuestions) {
                    Text(stringResource(Res.string.account_manage_questions))
                }
            }
            OutlinedButton(onClick = { if (sync.pendingChanges > 0) signingOut = true else viewModel.logout() }) {
                Text(stringResource(Res.string.account_logout))
            }
            Text(
                stringResource(Res.string.account_app_version, appVersion),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (signingOut) {
        ConfirmDialog(
            title = stringResource(Res.string.account_logout),
            text =
                stringResource(
                    if (viewModel.keepsPendingChanges) {
                        Res.string.account_logout_pending
                    } else {
                        Res.string.account_logout_pending_web
                    },
                ),
            confirmLabel = stringResource(Res.string.account_logout),
            onConfirm = viewModel::logout,
            onDismiss = { signingOut = false },
        )
    }
}

@Composable
private fun SyncSection(
    sync: SyncState,
    onSyncNow: () -> Unit,
) {
    val syncedAt = sync.syncedAt
    Text(stringResource(Res.string.account_sync_title), style = MaterialTheme.typography.titleMedium)
    Text(
        when {
            sync.isSyncing -> stringResource(Res.string.account_syncing)
            syncedAt != null -> stringResource(Res.string.account_synced_at, formatInstant(syncedAt))
            else -> stringResource(Res.string.account_never_synced)
        },
    )
    if (sync.pendingChanges > 0) Text(stringResource(Res.string.account_pending_changes, sync.pendingChanges))
    Button(onClick = onSyncNow, enabled = !sync.isSyncing) { Text(stringResource(Res.string.account_sync_now)) }
}

@Composable
private fun RejectedChanges(
    rejected: List<RejectedChange>,
    onDismiss: () -> Unit,
) {
    HorizontalDivider()
    Text(stringResource(Res.string.account_rejected_title), style = MaterialTheme.typography.titleMedium)
    rejected.forEach { (change, title) ->
        val what =
            when (change.entity) {
                GearItem.ENTITY.name -> Res.string.account_rejected_item
                Kit.ENTITY.name -> Res.string.account_rejected_kit
                Inspection.ENTITY.name -> Res.string.account_rejected_inspection
                UserSettings.ENTITY.name -> Res.string.account_rejected_settings
                else -> Res.string.account_rejected_other
            }
        Column {
            title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            Text(stringResource(what) + " " + reasonLabel(change.reason))
            Text(formatInstant(change.rejectedAt), style = MaterialTheme.typography.bodySmall)
        }
    }
    OutlinedButton(onClick = onDismiss) { Text(stringResource(Res.string.account_dismiss_rejected)) }
}

@Composable
private fun reasonLabel(reason: RejectionReason): String =
    stringResource(
        when (reason) {
            RejectionReason.FORBIDDEN -> Res.string.account_reason_forbidden
            RejectionReason.INVALID_PAYLOAD -> Res.string.account_reason_invalid
            RejectionReason.NOT_FOUND -> Res.string.account_reason_not_found
            RejectionReason.ALREADY_EXISTS -> Res.string.account_reason_exists
            RejectionReason.UNKNOWN_ENTITY, RejectionReason.UNKNOWN -> Res.string.account_reason_unknown
        },
    )

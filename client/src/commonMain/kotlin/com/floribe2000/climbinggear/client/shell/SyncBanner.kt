package com.floribe2000.climbinggear.client.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.sync.SyncProblem
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.core.ui.signalColors
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.account_login
import com.floribe2000.climbinggear.client.resources.core_retry
import com.floribe2000.climbinggear.client.resources.sync_changes_paused
import com.floribe2000.climbinggear.client.resources.sync_failed
import com.floribe2000.climbinggear.client.resources.sync_offline
import com.floribe2000.climbinggear.client.resources.sync_session_expired
import com.floribe2000.climbinggear.client.resources.sync_update_required
import org.jetbrains.compose.resources.stringResource

/** Explains at the bottom of every screen why the app is not up to date. Shows nothing if it is. */
@Composable
internal fun SyncBanner(
    sync: SyncState,
    sessionExpired: Boolean,
    onlineOnly: Boolean,
    onLogin: () -> Unit,
    onRetry: () -> Unit,
) {
    val problem = if (sessionExpired) SyncProblem.SIGNED_OUT else sync.problem ?: return
    val message =
        when (problem) {
            SyncProblem.SIGNED_OUT -> Res.string.sync_session_expired
            SyncProblem.UPDATE_REQUIRED -> Res.string.sync_update_required
            SyncProblem.OFFLINE -> if (onlineOnly) Res.string.sync_changes_paused else Res.string.sync_offline
            SyncProblem.FAILED -> Res.string.sync_failed
        }
    val color = MaterialTheme.signalColors.soon
    Surface(color = color.container, contentColor = color.content, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(message),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            when (problem) {
                SyncProblem.SIGNED_OUT -> BannerButton(stringResource(Res.string.account_login), onLogin)
                SyncProblem.UPDATE_REQUIRED -> Unit
                SyncProblem.OFFLINE, SyncProblem.FAILED -> BannerButton(stringResource(Res.string.core_retry), onRetry)
            }
        }
    }
}

@Composable
private fun BannerButton(
    label: String,
    onClick: () -> Unit,
) = TextButton(onClick = onClick) { Text(label, color = MaterialTheme.signalColors.soon.content) }

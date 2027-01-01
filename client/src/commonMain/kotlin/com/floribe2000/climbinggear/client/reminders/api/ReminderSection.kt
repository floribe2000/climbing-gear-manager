package com.floribe2000.climbinggear.client.reminders.api

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.reminders.ReminderSwitch
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.reminders_blocked
import com.floribe2000.climbinggear.client.resources.reminders_hint
import com.floribe2000.climbinggear.client.resources.reminders_open_settings
import com.floribe2000.climbinggear.client.resources.reminders_switch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin

/** Lets the user turn reminders on for this device. Shows nothing where the app cannot remind anybody. */
@Composable
fun ReminderSection() {
    val switch = getKoin().getOrNull<ReminderSwitch>() ?: return
    val state by switch.state.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(state.isOn, role = Role.Switch, onValueChange = switch::change),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.reminders_switch))
                Text(
                    stringResource(Res.string.reminders_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = state.isOn, onCheckedChange = null)
        }
        if (state.isOn && state.isBlocked) {
            Text(stringResource(Res.string.reminders_blocked), color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = switch::openSystemSettings) {
                Text(stringResource(Res.string.reminders_open_settings))
            }
        }
    }
}

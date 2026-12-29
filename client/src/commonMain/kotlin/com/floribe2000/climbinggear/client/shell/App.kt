package com.floribe2000.climbinggear.client.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.app_name
import com.floribe2000.climbinggear.client.resources.core_pending_changes
import org.jetbrains.compose.resources.stringResource

/** Root of the user interface, shared by the Android and the web app. Still a placeholder. */
@Composable
fun App(database: AppDatabase) {
    val outbox by remember(database) { database.syncDao().outbox() }.collectAsState(initial = null)
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(Res.string.app_name), style = MaterialTheme.typography.headlineMedium)
                outbox?.let { Text(stringResource(Res.string.core_pending_changes, it.size)) }
            }
        }
    }
}

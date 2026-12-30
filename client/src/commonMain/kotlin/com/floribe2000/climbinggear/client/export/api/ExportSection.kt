package com.floribe2000.climbinggear.client.export.api

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.export.ExportState
import com.floribe2000.climbinggear.client.export.ExportViewModel
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.export_action
import com.floribe2000.climbinggear.client.resources.export_explanation
import com.floribe2000.climbinggear.client.resources.export_failed
import com.floribe2000.climbinggear.client.resources.export_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Lets the user save all gear in a file. Part of the account page. */
@Composable
fun ExportSection() {
    val viewModel = koinViewModel<ExportViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isComplete by viewModel.isComplete.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(Res.string.export_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(Res.string.export_explanation))
        if (state == ExportState.FAILED) {
            Text(stringResource(Res.string.export_failed), color = MaterialTheme.colorScheme.error)
        }
        OutlinedButton(onClick = viewModel::export, enabled = isComplete && state != ExportState.RUNNING) {
            Text(stringResource(Res.string.export_action))
        }
    }
}

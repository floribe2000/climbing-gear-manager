package com.floribe2000.climbinggear.client.inspections.api

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.core.ui.DateField
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.inspections.InspectionsViewModel
import com.floribe2000.climbinggear.client.inspections.canBeChecked
import com.floribe2000.climbinggear.client.inspections.isBad
import com.floribe2000.climbinggear.client.inspections.outcomeLabel
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_cancel
import com.floribe2000.climbinggear.client.resources.ic_check
import com.floribe2000.climbinggear.client.resources.inspections_check_action
import com.floribe2000.climbinggear.client.resources.inspections_check_damaged
import com.floribe2000.climbinggear.client.resources.inspections_check_date
import com.floribe2000.climbinggear.client.resources.inspections_check_explanation
import com.floribe2000.climbinggear.client.resources.inspections_check_notes
import com.floribe2000.climbinggear.client.resources.inspections_check_with_questions
import com.floribe2000.climbinggear.client.resources.inspections_history_empty
import com.floribe2000.climbinggear.client.resources.inspections_history_title
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The past inspections of an item, and the ways to add one.
 *
 * @param onCheck opens the page with the questions for the item
 */
@Composable
fun ItemInspections(
    item: GearItem,
    onCheck: () -> Unit,
    onOpenInspection: (inspectionId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = koinViewModel<InspectionsViewModel>(key = item.id) { parametersOf(item.id) }
    val inspections by viewModel.inspections.collectAsStateWithLifecycle()
    val canEdit by viewModel.canEdit.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    var checking by rememberSaveable { mutableStateOf(false) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { checking = true },
            enabled = canEdit && item.condition.canBeChecked,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(painterResource(Res.drawable.ic_check), contentDescription = null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.inspections_check_action))
        }
        OutlinedButton(
            onClick = onCheck,
            enabled = canEdit && item.condition.canBeChecked,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(Res.string.inspections_check_with_questions))
        }
        Text(stringResource(Res.string.inspections_history_title), style = MaterialTheme.typography.titleMedium)
        inspections?.let { all ->
            if (all.isEmpty()) Text(stringResource(Res.string.inspections_history_empty))
            all.forEach { InspectionRow(it, onOpen = { onOpenInspection(it.id) }) }
        }
    }
    if (checking) {
        CheckDialog(
            isDamaged = item.condition == Condition.DAMAGED,
            today = today,
            canConfirm = canEdit,
            onDismiss = { checking = false },
            onConfirm = { date, notes ->
                checking = false
                viewModel.markChecked(date, notes)
            },
        )
    }
}

@Composable
private fun InspectionRow(
    inspection: Inspection,
    onOpen: () -> Unit,
) = Column(
    Modifier
        .fillMaxWidth()
        .clickable(onClick = onOpen)
        .heightIn(min = 48.dp)
        .padding(vertical = 8.dp),
    verticalArrangement = Arrangement.Center,
) {
    Text(
        formatDate(inspection.inspectedAt) + " · " + outcomeLabel(inspection.outcome),
        color = if (inspection.outcome.isBad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
    inspection.notes?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CheckDialog(
    isDamaged: Boolean,
    today: LocalDate,
    canConfirm: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (date: LocalDate, notes: String) -> Unit,
) {
    // Only what the user picked is kept, so that the default stays "today" after midnight.
    var pickedDate by rememberSaveable { mutableStateOf<String?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    val date = pickedDate?.let(LocalDate::parse) ?: today
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.inspections_check_action)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.inspections_check_explanation))
                if (isDamaged) {
                    Text(
                        stringResource(Res.string.inspections_check_damaged),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                DateField(
                    label = stringResource(Res.string.inspections_check_date),
                    value = date,
                    latest = today,
                    onValueChange = { pickedDate = it.toString() },
                )
                FormTextField(
                    label = stringResource(Res.string.inspections_check_notes),
                    value = notes,
                    onValueChange = { notes = it },
                    maxLength = GearItemRules.MAX_NOTES_LENGTH,
                    singleLine = false,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(date, notes) }, enabled = canConfirm) {
                Text(stringResource(Res.string.inspections_check_action))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.core_cancel)) } },
    )
}

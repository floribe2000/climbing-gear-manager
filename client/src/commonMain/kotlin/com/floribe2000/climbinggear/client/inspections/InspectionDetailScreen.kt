package com.floribe2000.climbinggear.client.inspections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.floribe2000.climbinggear.client.clubs.api.OwnerNote
import com.floribe2000.climbinggear.client.core.ui.ConfirmDialog
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Message
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.core.ui.formatDate
import com.floribe2000.climbinggear.client.inventory.api.conditionLabel
import com.floribe2000.climbinggear.client.inventory.api.itemTitle
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_decimal_separator
import com.floribe2000.climbinggear.client.resources.core_delete
import com.floribe2000.climbinggear.client.resources.core_no
import com.floribe2000.climbinggear.client.resources.core_yes
import com.floribe2000.climbinggear.client.resources.ic_delete
import com.floribe2000.climbinggear.client.resources.inspections_answer_failed
import com.floribe2000.climbinggear.client.resources.inspections_check_notes
import com.floribe2000.climbinggear.client.resources.inspections_condition_after
import com.floribe2000.climbinggear.client.resources.inspections_delete_explanation
import com.floribe2000.climbinggear.client.resources.inspections_delete_title
import com.floribe2000.climbinggear.client.resources.inspections_not_answered
import com.floribe2000.climbinggear.client.resources.inspections_not_found
import com.floribe2000.climbinggear.client.resources.inspections_open_item
import com.floribe2000.climbinggear.client.resources.inspections_outcome
import com.floribe2000.climbinggear.client.resources.inspections_session
import com.floribe2000.climbinggear.client.resources.inspections_without_questions
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** A check from the past with everything that was answered. */
@Composable
internal fun InspectionDetailScreen(
    inspectionId: String,
    onClose: () -> Unit,
    onOpenItem: (itemId: String) -> Unit,
) {
    val viewModel = koinViewModel<InspectionDetailViewModel> { parametersOf(inspectionId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var deleting by rememberSaveable { mutableStateOf(false) }
    val inspection = state.inspection
    Screen(
        title = inspection?.let { formatDate(it.inspectedAt) }.orEmpty(),
        onBack = onClose,
        actions = {
            if (inspection != null) {
                IconButton(onClick = { deleting = true }, enabled = state.canEdit) {
                    Icon(painterResource(Res.drawable.ic_delete), stringResource(Res.string.inspections_delete_title))
                }
            }
        },
    ) {
        when {
            inspection != null -> InspectionDetails(inspection, state, onOpenItem)
            state.isLoading -> Loading()
            else -> Message(stringResource(Res.string.inspections_not_found))
        }
    }
    if (deleting && inspection != null) {
        ConfirmDialog(
            title = stringResource(Res.string.inspections_delete_title),
            text = stringResource(Res.string.inspections_delete_explanation, formatDate(inspection.inspectedAt)),
            confirmLabel = stringResource(Res.string.core_delete),
            onConfirm = { viewModel.delete(onDeleted = onClose) },
            onDismiss = { deleting = false },
            canConfirm = state.canEdit,
        )
    }
}

@Composable
private fun InspectionDetails(
    inspection: Inspection,
    state: InspectionDetailState,
    onOpenItem: (itemId: String) -> Unit,
) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    state.item?.let { Text(it.tagId + " · " + itemTitle(it), style = MaterialTheme.typography.headlineSmall) }
    OwnerNote(inspection.owner)
    Fact(stringResource(Res.string.inspections_outcome), outcomeLabel(inspection.outcome), inspection.outcome.isBad)
    Fact(stringResource(Res.string.inspections_condition_after), conditionLabel(inspection.resultingCondition))
    state.sessionTitle?.let { Fact(stringResource(Res.string.inspections_session), it) }
    inspection.notes?.let { Fact(stringResource(Res.string.inspections_check_notes), it) }
    HorizontalDivider()
    if (inspection.answers.isEmpty()) Text(stringResource(Res.string.inspections_without_questions))
    inspection.answers.forEach { answer ->
        Fact(
            // Two parts of an item can have the same questions.
            listOfNotNull(answer.partNameSnapshot, answer.questionTextSnapshot).joinToString(": "),
            answerText(answer),
            isBad = answer.failed,
        )
    }
    state.item?.let { item ->
        OutlinedButton(onClick = { onOpenItem(item.id) }) { Text(stringResource(Res.string.inspections_open_item)) }
    }
}

@Composable
private fun Fact(
    label: String,
    value: String,
    isBad: Boolean = false,
) = Column {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, color = if (isBad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
}

/** The answer as it was given. Its question may have changed since then. */
@Composable
private fun answerText(answer: InspectionAnswer): String {
    val value =
        when (answer.valueBool) {
            true -> {
                stringResource(Res.string.core_yes)
            }

            false -> {
                stringResource(Res.string.core_no)
            }

            null -> {
                answer.valueChoice ?: answer.valueText ?: answer.valueNumber
                    ?.plainText
                    ?.replace(".", stringResource(Res.string.core_decimal_separator))
                    ?: stringResource(Res.string.inspections_not_answered)
            }
        }
    // A colour alone does not reach everybody.
    return if (answer.failed) stringResource(Res.string.inspections_answer_failed, value) else value
}

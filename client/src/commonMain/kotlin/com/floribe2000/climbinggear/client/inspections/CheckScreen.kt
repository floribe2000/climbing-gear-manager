package com.floribe2000.climbinggear.client.inspections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.clubs.api.OwnerNote
import com.floribe2000.climbinggear.client.core.ui.ChoiceField
import com.floribe2000.climbinggear.client.core.ui.ConfirmDialog
import com.floribe2000.climbinggear.client.core.ui.DateField
import com.floribe2000.climbinggear.client.core.ui.EditorScreen
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.inspections.api.CheckRoute
import com.floribe2000.climbinggear.client.inventory.api.conditionLabel
import com.floribe2000.climbinggear.client.inventory.api.itemTitle
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inspections_check_answer_like
import com.floribe2000.climbinggear.client.resources.inspections_check_condition_before
import com.floribe2000.climbinggear.client.resources.inspections_check_damaged
import com.floribe2000.climbinggear.client.resources.inspections_check_date
import com.floribe2000.climbinggear.client.resources.inspections_check_impossible
import com.floribe2000.climbinggear.client.resources.inspections_check_no_questions
import com.floribe2000.climbinggear.client.resources.inspections_check_notes
import com.floribe2000.climbinggear.client.resources.inspections_check_save
import com.floribe2000.climbinggear.client.resources.inspections_check_skip
import com.floribe2000.climbinggear.client.resources.inspections_check_title
import com.floribe2000.climbinggear.client.resources.inspections_condition_after
import com.floribe2000.climbinggear.client.resources.inspections_confirm_action
import com.floribe2000.climbinggear.client.resources.inspections_confirm_title
import com.floribe2000.climbinggear.client.resources.inspections_outcome
import com.floribe2000.climbinggear.client.resources.inspections_passes_anyway
import com.floribe2000.climbinggear.client.resources.inspections_questions_not_loaded
import com.floribe2000.climbinggear.client.resources.inspections_result_title
import com.floribe2000.climbinggear.client.resources.inspections_unanswered
import com.floribe2000.climbinggear.client.resources.inventory_errors
import com.floribe2000.climbinggear.client.resources.inventory_not_found
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.contract.inventory.GearPart
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The questions for one item, and what follows from the answers.
 *
 * @param onNext opens another item of the session
 */
@Composable
internal fun CheckScreen(
    route: CheckRoute,
    onClose: () -> Unit,
    onNext: (itemId: String) -> Unit,
) {
    val viewModel = koinViewModel<CheckViewModel> { parametersOf(route) }
    val state = viewModel.state
    var confirming by rememberSaveable { mutableStateOf(false) }

    fun goTo(itemId: String?) = if (itemId == null) onClose() else onNext(itemId)

    fun save() = viewModel.save(onSaved = ::goTo)

    fun trySave() = if (state != null && state.check.doubts.isNotEmpty()) confirming = true else save()

    EditorScreen(
        title =
            state?.let { stringResource(Res.string.inspections_check_title, it.check.item.tagId) }.orEmpty(),
        isChanged = state?.isChanged == true,
        canSave = state?.canSave == true,
        problems = state?.let { problems(it) }.orEmpty(),
        onSave = ::trySave,
        onClose = onClose,
        missing = stringResource(Res.string.inventory_not_found).takeIf { viewModel.isMissing },
        content =
            state?.let {
                {
                    CheckFields(
                        it,
                        onChange = viewModel::change,
                        onSkip = { goTo(it.session?.nextOpen(route.itemId)) },
                        onSave = ::trySave,
                    )
                }
            },
    )
    if (confirming && state != null) {
        ConfirmDialog(
            title = stringResource(Res.string.inspections_confirm_title),
            text =
                state.check.doubts
                    .map { doubtText(it, state.check) }
                    .joinToString("\n\n"),
            confirmLabel = stringResource(Res.string.inspections_confirm_action),
            onConfirm = ::save,
            onDismiss = { confirming = false },
            canConfirm = state.canSave,
        )
    }
}

@Composable
private fun problems(state: CheckState): List<String> =
    listOfNotNull(
        stringResource(Res.string.inspections_check_impossible).takeIf { !state.check.item.condition.canBeChecked },
        stringResource(Res.string.inventory_errors)
            .takeIf { state.showErrors && state.check.invalid.isNotEmpty() },
        stringResource(Res.string.inspections_questions_not_loaded).takeIf { state.hasNoQuestions },
    )

@Composable
private fun doubtText(
    doubt: Doubt,
    check: Check,
): String =
    when (doubt) {
        Doubt.UNANSWERED -> stringResource(Res.string.inspections_unanswered, check.unanswered)
        Doubt.NO_QUESTIONS -> stringResource(Res.string.inspections_check_no_questions)
        Doubt.PASSES_WITH_PROBLEM -> stringResource(Res.string.inspections_passes_anyway)
        Doubt.WAS_DAMAGED -> stringResource(Res.string.inspections_check_damaged)
    }

@Composable
private fun CheckFields(
    state: CheckState,
    onChange: ((Check) -> CheckForm) -> Unit,
    onSkip: () -> Unit,
    onSave: () -> Unit,
) {
    val check = state.check
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.session?.let { session ->
            Text(session.session.title + " · " + progressText(session), style = MaterialTheme.typography.labelLarge)
            // What was entered would be lost.
            if (!state.isChanged && session.nextOpen(check.item.id) != null) {
                TextButton(onClick = onSkip) { Text(stringResource(Res.string.inspections_check_skip)) }
            }
        }
        ItemSummary(check)
        state.similar?.let { similar ->
            OutlinedButton(
                onClick = { onChange { it.answerLike(similar.row.item, similar.inspection?.answers.orEmpty()) } },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(Res.string.inspections_check_answer_like, similar.row.item.tagId))
            }
        }
        val questions = check.questions.groupBy { it.part?.id }
        questions[null].orEmpty().forEach { Question(it, check, onChange) }
        check.item.parts.forEach { part ->
            PartSummary(part)
            val aboutPart = questions[part.id].orEmpty()
            // Otherwise the user would not notice that nothing was asked about this part.
            if (aboutPart.isEmpty()) Text(stringResource(Res.string.inspections_check_no_questions))
            aboutPart.forEach { Question(it, check, onChange) }
        }
        HorizontalDivider()
        ResultFields(state, onChange)
        Button(onClick = onSave, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.inspections_check_save))
        }
    }
}

@Composable
private fun Question(
    asked: AskedQuestion,
    check: Check,
    onChange: ((Check) -> CheckForm) -> Unit,
) = QuestionField(
    asked.question,
    answer = check.selected[asked.key] ?: AnswerForm(),
    isRemembered = asked.key in check.remembered && asked.key !in check.form.answers,
    isFailing = asked.key in check.failing,
    isInvalid = asked.key in check.invalid,
) { answer -> onChange { it.answer(asked.key, answer) } }

/** Everything below it is about this part. */
@Composable
private fun PartSummary(part: GearPart) {
    HorizontalDivider()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(part.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        part.tagId?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
        part.notes?.let { Notes(it) }
    }
}

@Composable
private fun Notes(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun ItemSummary(check: Check) {
    val item = check.item
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(itemTitle(item), style = MaterialTheme.typography.headlineSmall)
        OwnerNote(item.owner)
        Text(stringResource(Res.string.inspections_check_condition_before, conditionLabel(item.condition)))
        item.notes?.let { Notes(it) }
    }
}

@Composable
private fun ResultFields(
    state: CheckState,
    onChange: ((Check) -> CheckForm) -> Unit,
) {
    val check = state.check
    Text(stringResource(Res.string.inspections_result_title), style = MaterialTheme.typography.titleMedium)
    check.doubts.forEach { doubt ->
        Text(
            doubtText(doubt, check),
            color = if (doubt.isSerious) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }
    ChoiceField(
        label = stringResource(Res.string.inspections_outcome),
        value = check.outcome,
        options = InspectionOutcome.entries - InspectionOutcome.UNKNOWN,
        optionLabel = { outcomeLabel(it) },
        // The condition follows from the new outcome.
        onValueChange = { outcome -> onChange { it.form.copy(chosenOutcome = outcome, chosenCondition = null) } },
    )
    val conditions = check.outcome.possibleConditions
    ChoiceField(
        label = stringResource(Res.string.inspections_condition_after),
        value = check.condition,
        options = conditions,
        optionLabel = { conditionLabel(it) },
        onValueChange = { condition -> onChange { it.form.copy(chosenCondition = condition) } },
        enabled = conditions.size > 1,
    )
    DateField(
        label = stringResource(Res.string.inspections_check_date),
        value = check.form.pickedDate ?: state.today,
        latest = state.today,
        onValueChange = { date -> onChange { it.form.copy(pickedDate = date) } },
    )
    FormTextField(
        label = stringResource(Res.string.inspections_check_notes),
        value = check.form.notes,
        onValueChange = { text -> onChange { it.form.copy(notes = text) } },
        maxLength = GearItemRules.MAX_NOTES_LENGTH,
        singleLine = false,
    )
}

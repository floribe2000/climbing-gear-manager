package com.floribe2000.climbinggear.client.inspections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.gearconfig.api.localized
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_no
import com.floribe2000.climbinggear.client.resources.core_yes
import com.floribe2000.climbinggear.client.resources.inspections_answer
import com.floribe2000.climbinggear.client.resources.inspections_answer_fails
import com.floribe2000.climbinggear.client.resources.inspections_answer_not_a_number
import com.floribe2000.climbinggear.client.resources.inspections_answer_remembered
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inspections.InspectionRules
import org.jetbrains.compose.resources.stringResource

private const val MAX_NUMBER_LENGTH = 20

/**
 * One question and its answer.
 *
 * "Yes" is not good and "no" is not bad: that depends on the question. So only an answer that is failing stands out.
 *
 * @param isRemembered whether the [answer] comes from an earlier check. Touching it then confirms it.
 */
@Composable
internal fun QuestionField(
    question: ChecklistQuestion,
    answer: AnswerForm,
    isRemembered: Boolean,
    isFailing: Boolean,
    isInvalid: Boolean,
    onChange: (AnswerForm) -> Unit,
) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
        question.text.localized,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
    question.helpText?.let {
        Text(
            it.localized,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    when (question.type) {
        QuestionType.YES_NO -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(true to Res.string.core_yes, false to Res.string.core_no).forEach { (value, label) ->
                    AnswerChip(stringResource(label), answer.yes == value, isFailing) {
                        onChange(AnswerForm(yes = value.takeIf { answer.yes != value }))
                    }
                }
            }
        }

        QuestionType.CHOICE -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                question.choices.forEach { (text) ->
                    AnswerChip(text.localized, answer.choice == text.en, isFailing) {
                        onChange(AnswerForm(choice = text.en.takeIf { isRemembered || answer.choice != text.en }))
                    }
                }
            }
        }

        QuestionType.NUMBER -> {
            FormTextField(
                label = stringResource(Res.string.inspections_answer),
                value = answer.text,
                onValueChange = { onChange(AnswerForm(text = it)) },
                maxLength = MAX_NUMBER_LENGTH,
                keyboardType = KeyboardType.Decimal,
                error = stringResource(Res.string.inspections_answer_not_a_number).takeIf { isInvalid },
            )
        }

        QuestionType.TEXT -> {
            FormTextField(
                label = stringResource(Res.string.inspections_answer),
                value = answer.text,
                onValueChange = { onChange(AnswerForm(text = it)) },
                maxLength = InspectionRules.MAX_ANSWER_LENGTH,
                singleLine = false,
            )
        }

        QuestionType.UNKNOWN -> {
            // Not asked.
        }
    }
    if (isRemembered) {
        Text(
            stringResource(Res.string.inspections_answer_remembered),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (isFailing) {
        Text(
            stringResource(Res.string.inspections_answer_fails),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Touching the chosen answer again takes it back. */
@Composable
private fun AnswerChip(
    label: String,
    isChosen: Boolean,
    isFailing: Boolean,
    onClick: () -> Unit,
) = FilterChip(
    selected = isChosen,
    onClick = onClick,
    label = { Text(label) },
    colors =
        if (isFailing) {
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        } else {
            FilterChipDefaults.filterChipColors()
        },
)

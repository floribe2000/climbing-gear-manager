package com.floribe2000.climbinggear.client.gearconfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.ChoiceField
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.core.ui.SwitchField
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_no
import com.floribe2000.climbinggear.client.resources.core_yes
import com.floribe2000.climbinggear.client.resources.gearconfig_archived
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_add
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_de
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_en
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_fails
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_remembered
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_remembered_hint
import com.floribe2000.climbinggear.client.resources.gearconfig_choice_remove
import com.floribe2000.climbinggear.client.resources.gearconfig_choices_equal
import com.floribe2000.climbinggear.client.resources.gearconfig_choices_title
import com.floribe2000.climbinggear.client.resources.gearconfig_choices_too_few
import com.floribe2000.climbinggear.client.resources.gearconfig_fail_answer
import com.floribe2000.climbinggear.client.resources.gearconfig_fail_answer_none
import com.floribe2000.climbinggear.client.resources.gearconfig_question_archived_hint
import com.floribe2000.climbinggear.client.resources.gearconfig_question_help_de
import com.floribe2000.climbinggear.client.resources.gearconfig_question_help_en
import com.floribe2000.climbinggear.client.resources.gearconfig_question_help_hint
import com.floribe2000.climbinggear.client.resources.gearconfig_question_language_missing
import com.floribe2000.climbinggear.client.resources.gearconfig_question_text_de
import com.floribe2000.climbinggear.client.resources.gearconfig_question_text_en
import com.floribe2000.climbinggear.client.resources.gearconfig_question_type
import com.floribe2000.climbinggear.contract.gearconfig.QuestionRules
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What to show for `ChecklistQuestion.failAnswer`, because the field for choices needs a value for "neither". */
private enum class FailAnswer(
    val value: Boolean?,
    val label: StringResource,
) {
    YES(true, Res.string.core_yes),
    NO(false, Res.string.core_no),
    NEITHER(null, Res.string.gearconfig_fail_answer_none),
}

@Composable
internal fun QuestionFields(
    draft: ConfigDraft<QuestionForm>,
    onChange: ((QuestionForm) -> QuestionForm) -> Unit,
) {
    val form = draft.form
    val errors = if (draft.showErrors) form.errors else emptySet()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        QuestionTexts(form, errors, onChange)
        ChoiceField(
            label = stringResource(Res.string.gearconfig_question_type),
            value = form.type,
            options = QuestionType.entries - QuestionType.UNKNOWN,
            optionLabel = { typeLabel(it) },
            onValueChange = { type -> onChange { it.copy(type = type) } },
        )
        if (form.type == QuestionType.YES_NO) {
            ChoiceField(
                label = stringResource(Res.string.gearconfig_fail_answer),
                value = FailAnswer.entries.single { it.value == form.failAnswer },
                options = FailAnswer.entries,
                optionLabel = { stringResource(it.label) },
                onValueChange = { answer -> onChange { it.copy(failAnswer = answer.value) } },
            )
        }
        if (form.type == QuestionType.CHOICE) {
            Choices(form.choices, errors) { choices -> onChange { it.copy(choices = choices) } }
        }
        SwitchField(
            label = stringResource(Res.string.gearconfig_archived),
            hint = stringResource(Res.string.gearconfig_question_archived_hint),
            checked = form.archived,
            onCheckedChange = { archived -> onChange { it.copy(archived = archived) } },
        )
    }
}

@Composable
private fun QuestionTexts(
    form: QuestionForm,
    errors: Set<QuestionFormError>,
    onChange: ((QuestionForm) -> QuestionForm) -> Unit,
) {
    val missing = stringResource(Res.string.gearconfig_question_language_missing)
    FormTextField(
        label = stringResource(Res.string.gearconfig_question_text_en),
        value = form.text.en,
        onValueChange = { text -> onChange { it.copy(text = it.text.copy(en = text)) } },
        maxLength = QuestionRules.MAX_TEXT_LENGTH,
        singleLine = false,
        error = missing.takeIf { QuestionFormError.TEXT_EN in errors },
    )
    FormTextField(
        label = stringResource(Res.string.gearconfig_question_text_de),
        value = form.text.de,
        onValueChange = { text -> onChange { it.copy(text = it.text.copy(de = text)) } },
        maxLength = QuestionRules.MAX_TEXT_LENGTH,
        singleLine = false,
        error = missing.takeIf { QuestionFormError.TEXT_DE in errors },
    )
    FormTextField(
        label = stringResource(Res.string.gearconfig_question_help_en),
        value = form.help.en,
        onValueChange = { text -> onChange { it.copy(help = it.help.copy(en = text)) } },
        maxLength = QuestionRules.MAX_HELP_LENGTH,
        singleLine = false,
        error = missing.takeIf { QuestionFormError.HELP_EN in errors },
        hint = stringResource(Res.string.gearconfig_question_help_hint),
    )
    FormTextField(
        label = stringResource(Res.string.gearconfig_question_help_de),
        value = form.help.de,
        onValueChange = { text -> onChange { it.copy(help = it.help.copy(de = text)) } },
        maxLength = QuestionRules.MAX_HELP_LENGTH,
        singleLine = false,
        error = missing.takeIf { QuestionFormError.HELP_DE in errors },
    )
}

@Composable
private fun ColumnScope.Choices(
    choices: List<ChoiceForm>,
    errors: Set<QuestionFormError>,
    onChange: (List<ChoiceForm>) -> Unit,
) {
    Text(stringResource(Res.string.gearconfig_choices_title), style = MaterialTheme.typography.titleMedium)
    choiceProblems(errors).forEach { Text(it, color = MaterialTheme.colorScheme.error) }
    choices.forEachIndexed { index, choice ->
        ChoiceCard(
            number = index + 1,
            choice = choice,
            onChange = { changed -> onChange(choices.mapIndexed { i, old -> if (i == index) changed else old }) },
            onRemove = { onChange(choices.filterIndexed { i, _ -> i != index }) },
        )
    }
    if (choices.size < QuestionRules.MAX_CHOICES) {
        OutlinedButton(onClick = { onChange(choices + ChoiceForm()) }) {
            Text(stringResource(Res.string.gearconfig_choice_add))
        }
    }
}

@Composable
private fun choiceProblems(errors: Set<QuestionFormError>): List<String> =
    listOfNotNull(
        stringResource(Res.string.gearconfig_question_language_missing)
            .takeIf { QuestionFormError.CHOICE_EMPTY in errors },
        stringResource(Res.string.gearconfig_choices_equal)
            .takeIf { QuestionFormError.CHOICES_EQUAL in errors },
        stringResource(Res.string.gearconfig_choices_too_few, QuestionRules.MIN_CHOICES)
            .takeIf { QuestionFormError.CHOICES_TOO_FEW in errors },
    )

@Composable
private fun ChoiceCard(
    number: Int,
    choice: ChoiceForm,
    onChange: (ChoiceForm) -> Unit,
    onRemove: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FormTextField(
                label = stringResource(Res.string.gearconfig_choice_en, number),
                value = choice.text.en,
                onValueChange = { onChange(choice.copy(text = choice.text.copy(en = it))) },
                maxLength = QuestionRules.MAX_CHOICE_LENGTH,
            )
            FormTextField(
                label = stringResource(Res.string.gearconfig_choice_de, number),
                value = choice.text.de,
                onValueChange = { onChange(choice.copy(text = choice.text.copy(de = it))) },
                maxLength = QuestionRules.MAX_CHOICE_LENGTH,
            )
            SwitchField(
                label = stringResource(Res.string.gearconfig_choice_fails),
                checked = choice.fails,
                onCheckedChange = { onChange(choice.copy(fails = it)) },
            )
            SwitchField(
                label = stringResource(Res.string.gearconfig_choice_remembered),
                hint = stringResource(Res.string.gearconfig_choice_remembered_hint),
                checked = choice.remembered,
                onCheckedChange = { onChange(choice.copy(remembered = it)) },
            )
            TextButton(onClick = onRemove) { Text(stringResource(Res.string.gearconfig_choice_remove)) }
        }
    }
}

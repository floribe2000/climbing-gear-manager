package com.floribe2000.climbinggear.client.gearconfig

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.core.ui.AddButton
import com.floribe2000.climbinggear.client.core.ui.EditorScreen
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionEditorRoute
import com.floribe2000.climbinggear.client.gearconfig.api.localized
import com.floribe2000.climbinggear.client.inventory.api.categoryLabel
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_no
import com.floribe2000.climbinggear.client.resources.core_yes
import com.floribe2000.climbinggear.client.resources.gearconfig_fail_row
import com.floribe2000.climbinggear.client.resources.gearconfig_question_add
import com.floribe2000.climbinggear.client.resources.gearconfig_question_edit
import com.floribe2000.climbinggear.client.resources.gearconfig_question_missing
import com.floribe2000.climbinggear.client.resources.gearconfig_questions_count
import com.floribe2000.climbinggear.client.resources.gearconfig_questions_hint
import com.floribe2000.climbinggear.client.resources.gearconfig_questions_title
import com.floribe2000.climbinggear.client.resources.gearconfig_type_choice
import com.floribe2000.climbinggear.client.resources.gearconfig_type_number
import com.floribe2000.climbinggear.client.resources.gearconfig_type_text
import com.floribe2000.climbinggear.client.resources.gearconfig_type_unknown
import com.floribe2000.climbinggear.client.resources.gearconfig_type_yes_no
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inventory.Category
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Questions belong to a category, so this comes first. */
@Composable
internal fun QuestionCategoriesScreen(
    onBack: () -> Unit,
    onOpen: (Category) -> Unit,
) {
    val counts by koinViewModel<QuestionCategoriesViewModel>().counts.collectAsStateWithLifecycle()
    Screen(title = stringResource(Res.string.gearconfig_questions_title), onBack = onBack) {
        val known = counts
        if (known == null) {
            Loading()
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(Category.selectable) { category ->
                    ListItem(
                        supportingContent = {
                            Text(stringResource(Res.string.gearconfig_questions_count, known[category] ?: 0))
                        },
                        modifier = Modifier.clickable { onOpen(category) },
                    ) {
                        Text(categoryLabel(category))
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

/** The questions for one category in the order in which they are asked. */
@Composable
internal fun QuestionListScreen(
    category: Category,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (id: String) -> Unit,
) {
    val viewModel = koinViewModel<QuestionListViewModel> { parametersOf(category) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    Screen(
        title = categoryLabel(category),
        onBack = onBack,
        floatingActionButton = { AddButton(stringResource(Res.string.gearconfig_question_add), onAdd) },
    ) {
        ConfigList(state, stringResource(Res.string.gearconfig_questions_hint), {
            it.text.localized
        }, viewModel::move) { question, buttons ->
            ListItem(
                supportingContent = {
                    Column {
                        Text(typeLabel(question.type))
                        failingAnswers(question)?.let { Text(stringResource(Res.string.gearconfig_fail_row, it)) }
                    }
                },
                trailingContent = buttons,
                modifier = Modifier.clickable { onEdit(question.id) },
            ) {
                Text(question.text.localized)
            }
            HorizontalDivider()
        }
    }
}

/** Null if every answer is only recorded. */
@Composable
private fun failingAnswers(question: ChecklistQuestion): String? =
    when (question.failAnswer) {
        true -> {
            stringResource(Res.string.core_yes)
        }

        false -> {
            stringResource(Res.string.core_no)
        }

        null -> {
            question.choices
                .filter { it.fails }
                .joinToString { it.text.localized }
                .ifEmpty { null }
        }
    }

@Composable
internal fun typeLabel(type: QuestionType): String =
    stringResource(
        when (type) {
            QuestionType.YES_NO -> Res.string.gearconfig_type_yes_no
            QuestionType.CHOICE -> Res.string.gearconfig_type_choice
            QuestionType.NUMBER -> Res.string.gearconfig_type_number
            QuestionType.TEXT -> Res.string.gearconfig_type_text
            QuestionType.UNKNOWN -> Res.string.gearconfig_type_unknown
        },
    )

@Composable
internal fun QuestionEditorScreen(
    route: QuestionEditorRoute,
    onClose: () -> Unit,
) {
    val viewModel = koinViewModel<QuestionEditorViewModel> { parametersOf(route) }
    val draft = viewModel.draft
    EditorScreen(
        title =
            stringResource(
                if (route.id == null) Res.string.gearconfig_question_add else Res.string.gearconfig_question_edit,
            ),
        isChanged = draft?.isChanged == true,
        canSave = draft?.isSaving == false,
        problems = draft?.let { problems(it, isValid = it.form.errors.isEmpty()) }.orEmpty(),
        onSave = { viewModel.save(onSaved = onClose) },
        onClose = onClose,
        missing = stringResource(Res.string.gearconfig_question_missing).takeIf { viewModel.isMissing },
        content = draft?.let { { QuestionFields(it, viewModel::change) } },
    )
}

package com.floribe2000.climbinggear.client.gearconfig

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.core.ui.AddButton
import com.floribe2000.climbinggear.client.core.ui.EditorScreen
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.core.ui.Screen
import com.floribe2000.climbinggear.client.core.ui.SwitchField
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.gearconfig_archived
import com.floribe2000.climbinggear.client.resources.gearconfig_check_interval
import com.floribe2000.climbinggear.client.resources.gearconfig_check_interval_row
import com.floribe2000.climbinggear.client.resources.gearconfig_first_use
import com.floribe2000.climbinggear.client.resources.gearconfig_first_use_row
import com.floribe2000.climbinggear.client.resources.gearconfig_lifetime
import com.floribe2000.climbinggear.client.resources.gearconfig_lifetime_row
import com.floribe2000.climbinggear.client.resources.gearconfig_material_add
import com.floribe2000.climbinggear.client.resources.gearconfig_material_archived_hint
import com.floribe2000.climbinggear.client.resources.gearconfig_material_description
import com.floribe2000.climbinggear.client.resources.gearconfig_material_description_hint
import com.floribe2000.climbinggear.client.resources.gearconfig_material_edit
import com.floribe2000.climbinggear.client.resources.gearconfig_material_missing
import com.floribe2000.climbinggear.client.resources.gearconfig_material_name
import com.floribe2000.climbinggear.client.resources.gearconfig_materials_hint
import com.floribe2000.climbinggear.client.resources.gearconfig_materials_title
import com.floribe2000.climbinggear.client.resources.gearconfig_no_limit
import com.floribe2000.climbinggear.client.resources.gearconfig_save_failed
import com.floribe2000.climbinggear.client.resources.gearconfig_worn_interval
import com.floribe2000.climbinggear.client.resources.gearconfig_worn_interval_hint
import com.floribe2000.climbinggear.client.resources.gearconfig_years
import com.floribe2000.climbinggear.client.resources.inventory_error_number
import com.floribe2000.climbinggear.client.resources.inventory_error_required
import com.floribe2000.climbinggear.client.resources.inventory_errors
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.MaterialRules
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.roundToInt

/** All materials in the order in which they are offered. */
@Composable
internal fun MaterialListScreen(
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (id: String) -> Unit,
) {
    val viewModel = koinViewModel<MaterialListViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    Screen(
        title = stringResource(Res.string.gearconfig_materials_title),
        onBack = onBack,
        floatingActionButton = { AddButton(stringResource(Res.string.gearconfig_material_add), onAdd) },
    ) {
        ConfigList(state, stringResource(Res.string.gearconfig_materials_hint), {
            it.name
        }, viewModel::move) { material, buttons ->
            MaterialRow(material, onClick = { onEdit(material.id) }, buttons)
        }
    }
}

@Composable
private fun MaterialRow(
    material: Material,
    onClick: () -> Unit,
    buttons: (@Composable () -> Unit)?,
) {
    ListItem(
        supportingContent = {
            Column {
                material.description?.let { Text(it) }
                Text(rules(material))
            }
        },
        trailingContent = buttons,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(material.name)
    }
    HorizontalDivider()
}

/** The interval and how long an item may be used, whichever limit is set. */
@Composable
private fun rules(material: Material): String =
    listOfNotNull(
        stringResource(Res.string.gearconfig_check_interval_row, material.checkIntervalDays),
        material.maxLifetimeFromManufactureDays?.let { stringResource(Res.string.gearconfig_lifetime_row, it) },
        material.maxLifetimeFromFirstUseDays?.let { stringResource(Res.string.gearconfig_first_use_row, it) },
    ).joinToString("\n")

/** @param materialId null to create a new one */
@Composable
internal fun MaterialEditorScreen(
    materialId: String?,
    onClose: () -> Unit,
) {
    val viewModel = koinViewModel<MaterialEditorViewModel> { parametersOf(materialId) }
    val draft = viewModel.draft
    EditorScreen(
        title =
            stringResource(
                if (materialId == null) Res.string.gearconfig_material_add else Res.string.gearconfig_material_edit,
            ),
        isChanged = draft?.isChanged == true,
        canSave = draft?.isSaving == false,
        problems = draft?.let { problems(it, isValid = it.form.errors.isEmpty()) }.orEmpty(),
        onSave = { viewModel.save(onSaved = onClose) },
        onClose = onClose,
        missing = stringResource(Res.string.gearconfig_material_missing).takeIf { viewModel.isMissing },
        content = draft?.let { { MaterialFields(it, viewModel::change) } },
    )
}

@Composable
internal fun problems(
    draft: ConfigDraft<*>,
    isValid: Boolean,
): List<String> =
    listOfNotNull(
        stringResource(Res.string.inventory_errors).takeIf { draft.showErrors && !isValid },
        stringResource(Res.string.gearconfig_save_failed).takeIf { draft.hasFailed },
    )

@Composable
private fun MaterialFields(
    draft: ConfigDraft<MaterialForm>,
    onChange: ((MaterialForm) -> MaterialForm) -> Unit,
) {
    val form = draft.form
    val errors = if (draft.showErrors) form.errors else emptySet()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FormTextField(
            label = stringResource(Res.string.gearconfig_material_name),
            value = form.name,
            onValueChange = { text -> onChange { it.copy(name = text) } },
            maxLength = MaterialRules.MAX_NAME_LENGTH,
            error =
                stringResource(Res.string.inventory_error_required)
                    .takeIf { MaterialFormError.NAME_MISSING in errors },
        )
        FormTextField(
            label = stringResource(Res.string.gearconfig_material_description),
            value = form.description,
            onValueChange = { text -> onChange { it.copy(description = text) } },
            maxLength = MaterialRules.MAX_DESCRIPTION_LENGTH,
            hint = stringResource(Res.string.gearconfig_material_description_hint),
        )
        DaysField(
            label = stringResource(Res.string.gearconfig_check_interval),
            value = form.checkInterval,
            isInvalid = MaterialFormError.CHECK_INTERVAL in errors,
        ) { text -> onChange { it.copy(checkInterval = text) } }
        DaysField(
            label = stringResource(Res.string.gearconfig_worn_interval),
            value = form.wornCheckInterval,
            isInvalid = MaterialFormError.WORN_CHECK_INTERVAL in errors,
            hintIfEmpty = stringResource(Res.string.gearconfig_worn_interval_hint),
        ) { text -> onChange { it.copy(wornCheckInterval = text) } }
        DaysField(
            label = stringResource(Res.string.gearconfig_lifetime),
            value = form.lifetime,
            isInvalid = MaterialFormError.LIFETIME in errors,
            hintIfEmpty = stringResource(Res.string.gearconfig_no_limit),
        ) { text -> onChange { it.copy(lifetime = text) } }
        DaysField(
            label = stringResource(Res.string.gearconfig_first_use),
            value = form.lifetimeFromFirstUse,
            isInvalid = MaterialFormError.LIFETIME_FROM_FIRST_USE in errors,
            hintIfEmpty = stringResource(Res.string.gearconfig_no_limit),
        ) { text -> onChange { it.copy(lifetimeFromFirstUse = text) } }
        SwitchField(
            label = stringResource(Res.string.gearconfig_archived),
            hint = stringResource(Res.string.gearconfig_material_archived_hint),
            checked = form.archived,
            onCheckedChange = { archived -> onChange { it.copy(archived = archived) } },
        )
    }
}

/** A number of days. Long times are also shown in years, because nobody thinks of ten years as 3652 days. */
@Composable
private fun DaysField(
    label: String,
    value: String,
    isInvalid: Boolean,
    hintIfEmpty: String? = null,
    onValueChange: (String) -> Unit,
) {
    val years = MaterialForm.days(value)?.let { (it / DAYS_PER_YEAR).roundToInt() } ?: 0
    FormTextField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        maxLength = MAX_NUMBER_LENGTH,
        error = stringResource(Res.string.inventory_error_number, 1, GearItemRules.MAX_DAYS).takeIf { isInvalid },
        hint =
            when {
                value.isBlank() -> hintIfEmpty
                years > 1 -> stringResource(Res.string.gearconfig_years, years)
                else -> null
            },
        keyboardType = KeyboardType.Number,
    )
}

private const val DAYS_PER_YEAR = 365.25
private const val MAX_NUMBER_LENGTH = 5

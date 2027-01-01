package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.text.input.KeyboardType
import com.floribe2000.climbinggear.client.core.ui.ChoiceField
import com.floribe2000.climbinggear.client.core.ui.DateField
import com.floribe2000.climbinggear.client.core.ui.FormTextField
import com.floribe2000.climbinggear.client.inventory.api.categoryLabel
import com.floribe2000.climbinggear.client.inventory.api.conditionLabel
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inventory_brand
import com.floribe2000.climbinggear.client.resources.inventory_category
import com.floribe2000.climbinggear.client.resources.inventory_check_interval
import com.floribe2000.climbinggear.client.resources.inventory_condition
import com.floribe2000.climbinggear.client.resources.inventory_count
import com.floribe2000.climbinggear.client.resources.inventory_count_hint
import com.floribe2000.climbinggear.client.resources.inventory_count_result
import com.floribe2000.climbinggear.client.resources.inventory_error_invalid
import com.floribe2000.climbinggear.client.resources.inventory_error_number
import com.floribe2000.climbinggear.client.resources.inventory_error_required
import com.floribe2000.climbinggear.client.resources.inventory_error_tag_length
import com.floribe2000.climbinggear.client.resources.inventory_error_tag_number
import com.floribe2000.climbinggear.client.resources.inventory_first_use_date
import com.floribe2000.climbinggear.client.resources.inventory_lifetime
import com.floribe2000.climbinggear.client.resources.inventory_manufacture_date
import com.floribe2000.climbinggear.client.resources.inventory_materials_missing
import com.floribe2000.climbinggear.client.resources.inventory_model
import com.floribe2000.climbinggear.client.resources.inventory_name
import com.floribe2000.climbinggear.client.resources.inventory_purchase_date
import com.floribe2000.climbinggear.client.resources.inventory_retired_at
import com.floribe2000.climbinggear.client.resources.inventory_retired_reason
import com.floribe2000.climbinggear.client.resources.inventory_rule_of_material
import com.floribe2000.climbinggear.client.resources.inventory_rule_unlimited
import com.floribe2000.climbinggear.client.resources.inventory_rules_title
import com.floribe2000.climbinggear.client.resources.inventory_serial
import com.floribe2000.climbinggear.client.resources.inventory_serial_hint
import com.floribe2000.climbinggear.client.resources.inventory_tag_duplicate
import com.floribe2000.climbinggear.client.resources.inventory_tag_duplicates
import com.floribe2000.climbinggear.client.resources.inventory_tag_hint
import com.floribe2000.climbinggear.client.resources.inventory_tag_id
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.AttributeSchema
import com.floribe2000.climbinggear.contract.inventory.AttributeSpec
import com.floribe2000.climbinggear.contract.inventory.AttributeType
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import org.jetbrains.compose.resources.stringResource

internal const val MAX_NUMBER_LENGTH = 10

internal typealias FormChange = ((ItemForm) -> ItemForm) -> Unit

/** @param canCreateSeveral offers to create several items at once */
@Composable
internal fun IdentityFields(
    state: ItemEditorState,
    canCreateSeveral: Boolean,
    onChange: FormChange,
) {
    val form = state.form
    FormTextField(
        label = stringResource(Res.string.inventory_tag_id),
        value = form.tagId,
        onValueChange = { text -> onChange { it.copy(tagId = text) } },
        maxLength = GearItemRules.MAX_TAG_ID_LENGTH,
        error = tagError(state.errors),
        hint = tagHint(state),
    )
    if (canCreateSeveral) {
        FormTextField(
            label = stringResource(Res.string.inventory_count),
            value = form.count,
            onValueChange = { text -> onChange { it.copy(count = text) } },
            maxLength = MAX_NUMBER_LENGTH,
            error =
                stringResource(Res.string.inventory_error_number, 1, ItemForm.MAX_COUNT)
                    .takeIf { ItemFormError.COUNT_INVALID in state.errors },
            hint =
                if (state.tagIds.size > 1) {
                    stringResource(Res.string.inventory_count_result, state.tagIds.first(), state.tagIds.last())
                } else {
                    stringResource(Res.string.inventory_count_hint)
                },
            keyboardType = KeyboardType.Number,
        )
    }
    // Every piece has its own number, so there is no place for it while several items are created.
    if (!form.isForSeveralItems) {
        FormTextField(
            label = stringResource(Res.string.inventory_serial),
            value = form.manufacturerSerial,
            onValueChange = { text -> onChange { it.copy(manufacturerSerial = text) } },
            maxLength = GearItemRules.MAX_SHORT_TEXT_LENGTH,
            hint = stringResource(Res.string.inventory_serial_hint),
        )
    }
}

@Composable
private fun tagError(errors: Set<ItemFormError>): String? =
    when {
        ItemFormError.TAG_MISSING in errors -> stringResource(Res.string.inventory_error_required)
        ItemFormError.TAG_WITHOUT_NUMBER in errors -> stringResource(Res.string.inventory_error_tag_number)
        ItemFormError.TAG_TOO_LONG in errors -> stringResource(Res.string.inventory_error_tag_length)
        else -> null
    }

@Composable
private fun tagHint(state: ItemEditorState): String =
    when {
        state.duplicateTags.isEmpty() -> {
            stringResource(Res.string.inventory_tag_hint)
        }

        state.tagIds.size == 1 -> {
            stringResource(Res.string.inventory_tag_duplicate)
        }

        else -> {
            stringResource(Res.string.inventory_tag_duplicates, state.duplicateTags.joinToString())
        }
    }

@Composable
internal fun DescriptionFields(
    state: ItemEditorState,
    onChange: FormChange,
) {
    val form = state.form
    val required = stringResource(Res.string.inventory_error_required)
    ChoiceField(
        label = stringResource(Res.string.inventory_category),
        value = form.category,
        options = Category.selectable,
        optionLabel = { categoryLabel(it) },
        onValueChange = { category -> onChange { it.copy(category = category) } },
        error = required.takeIf { ItemFormError.CATEGORY_MISSING in state.errors },
    )
    MaterialField(
        value = state.material,
        materials = state.materials.orEmpty(),
        isMissing = ItemFormError.MATERIAL_MISSING in state.errors,
        onValueChange = { material -> onChange { it.copy(materialId = material.id) } },
    )
    if (state.materials?.isEmpty() == true) Text(stringResource(Res.string.inventory_materials_missing))
    ShortTextField(
        stringResource(Res.string.inventory_brand),
        form.brand,
    ) { text -> onChange { it.copy(brand = text) } }
    ShortTextField(
        stringResource(Res.string.inventory_model),
        form.model,
    ) { text -> onChange { it.copy(model = text) } }
    ShortTextField(stringResource(Res.string.inventory_name), form.name) { text -> onChange { it.copy(name = text) } }
    form.category?.let(AttributeSchema::forCategory).orEmpty().forEach { spec ->
        // Otherwise a field would keep the state of the one it replaces when the category changes.
        key(spec.key) {
            AttributeField(
                spec,
                value = form.attributes[spec.key].orEmpty(),
                isInvalid = spec.key in state.invalidAttributes,
                onValueChange = { value -> onChange { it.withAttribute(spec.key, value) } },
            )
        }
    }
}

@Composable
private fun AttributeField(
    spec: AttributeSpec,
    value: String,
    isInvalid: Boolean,
    onValueChange: (String) -> Unit,
) {
    when (val type = spec.type) {
        is AttributeType.Decimal -> {
            FormTextField(
                label = attributeLabel(spec.key),
                value = value,
                onValueChange = onValueChange,
                maxLength = GearItemRules.MAX_SHORT_TEXT_LENGTH,
                error =
                    stringResource(Res.string.inventory_error_number, type.min.toInt(), type.max.toInt())
                        .takeIf { isInvalid },
                keyboardType = KeyboardType.Decimal,
            )
        }

        is AttributeType.Choice -> {
            ChoiceField(
                label = attributeLabel(spec.key),
                value = value.ifEmpty { null },
                options = type.values,
                optionLabel = { attributeValueLabel(it) },
                onValueChange = onValueChange,
                error = stringResource(Res.string.inventory_error_invalid).takeIf { isInvalid },
                onClear = { onValueChange("") },
            )
        }
    }
}

@Composable
internal fun ConditionFields(
    state: ItemEditorState,
    onChange: FormChange,
) {
    val form = state.form
    ChoiceField(
        label = stringResource(Res.string.inventory_condition),
        value = form.condition,
        options = Condition.selectable,
        optionLabel = { conditionLabel(it) },
        onValueChange = { condition -> onChange { it.copy(condition = condition) } },
    )
    if (form.condition != Condition.RETIRED) return
    DateField(
        label = stringResource(Res.string.inventory_retired_at),
        value = form.retiredAt ?: state.latestDate,
        latest = state.latestDate,
        onValueChange = { date -> onChange { it.copy(retiredAt = date) } },
    )
    ShortTextField(
        stringResource(Res.string.inventory_retired_reason),
        form.retiredReason,
    ) { text -> onChange { it.copy(retiredReason = text) } }
}

@Composable
internal fun DateFields(
    state: ItemEditorState,
    onChange: FormChange,
) {
    val form = state.form
    DateField(
        label = stringResource(Res.string.inventory_manufacture_date),
        value = form.manufactureDate,
        latest = state.latestDate,
        onValueChange = { date -> onChange { it.copy(manufactureDate = date) } },
        onClear = { onChange { it.copy(manufactureDate = null) } },
    )
    DateField(
        label = stringResource(Res.string.inventory_purchase_date),
        value = form.purchaseDate,
        latest = state.latestDate,
        onValueChange = { date -> onChange { it.copy(purchaseDate = date) } },
        onClear = { onChange { it.copy(purchaseDate = null) } },
    )
    DateField(
        label = stringResource(Res.string.inventory_first_use_date),
        value = form.firstUseDate,
        latest = state.latestDate,
        onValueChange = { date -> onChange { it.copy(firstUseDate = date) } },
        onClear = { onChange { it.copy(firstUseDate = null) } },
    )
}

/** Rules of the manufacturer that differ from those of the material. */
@Composable
internal fun RuleFields(
    state: ItemEditorState,
    onChange: FormChange,
) {
    val form = state.form
    val invalid = stringResource(Res.string.inventory_error_number, 1, GearItemRules.MAX_DAYS)
    val material = state.material
    Text(stringResource(Res.string.inventory_rules_title), style = MaterialTheme.typography.titleMedium)
    FormTextField(
        label = stringResource(Res.string.inventory_check_interval),
        value = form.checkIntervalDays,
        onValueChange = { text -> onChange { it.copy(checkIntervalDays = text) } },
        maxLength = MAX_NUMBER_LENGTH,
        error = invalid.takeIf { ItemFormError.CHECK_INTERVAL_INVALID in state.errors },
        hint = material?.let { stringResource(Res.string.inventory_rule_of_material, it.checkIntervalDays) },
        keyboardType = KeyboardType.Number,
    )
    LifetimeField(
        value = form.lifetimeDays,
        material = material,
        isInvalid = ItemFormError.LIFETIME_INVALID in state.errors,
        onValueChange = { text -> onChange { it.copy(lifetimeDays = text) } },
    )
}

/** @param material what limits the lifetime if nothing is entered, or null if it is not chosen yet */
@Composable
internal fun LifetimeField(
    value: String,
    material: Material?,
    isInvalid: Boolean,
    onValueChange: (String) -> Unit,
) = FormTextField(
    label = stringResource(Res.string.inventory_lifetime),
    value = value,
    onValueChange = onValueChange,
    maxLength = MAX_NUMBER_LENGTH,
    error = stringResource(Res.string.inventory_error_number, 1, GearItemRules.MAX_DAYS).takeIf { isInvalid },
    hint =
        material?.let {
            it.maxLifetimeFromManufactureDays?.let { days ->
                stringResource(Res.string.inventory_rule_of_material, days)
            } ?: stringResource(Res.string.inventory_rule_unlimited)
        },
    keyboardType = KeyboardType.Number,
)

@Composable
internal fun ShortTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) = FormTextField(label, value, onValueChange, maxLength = GearItemRules.MAX_SHORT_TEXT_LENGTH)

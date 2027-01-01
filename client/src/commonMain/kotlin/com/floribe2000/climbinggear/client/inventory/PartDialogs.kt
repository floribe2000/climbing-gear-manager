package com.floribe2000.climbinggear.client.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.core.ui.DateField
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_cancel
import com.floribe2000.climbinggear.client.resources.core_save
import com.floribe2000.climbinggear.client.resources.inventory_first_use_date
import com.floribe2000.climbinggear.client.resources.inventory_manufacture_date
import com.floribe2000.climbinggear.client.resources.inventory_part_replace
import com.floribe2000.climbinggear.client.resources.inventory_part_replace_hint
import com.floribe2000.climbinggear.client.resources.inventory_split_action
import com.floribe2000.climbinggear.client.resources.inventory_split_body
import com.floribe2000.climbinggear.client.resources.inventory_split_confirm
import com.floribe2000.climbinggear.client.resources.inventory_split_hint
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Asks for everything that an entry about the part that ages first does not say, see [EntryAsPart]. */
@Composable
internal fun EntryAsPartDialog(
    materials: List<Material>,
    latestDate: LocalDate,
    onConfirm: (EntryAsPart) -> Unit,
    onDismiss: () -> Unit,
) {
    var entry by rememberSaveableForm(EntryAsPart())
    FormDialog(
        title = stringResource(Res.string.inventory_split_action),
        hint = stringResource(Res.string.inventory_split_hint),
        confirmLabel = stringResource(Res.string.inventory_split_confirm),
        canConfirm = entry.isComplete,
        onConfirm = { onConfirm(entry) },
        onDismiss = onDismiss,
    ) {
        PartIdentityFields(
            name = entry.name,
            category = entry.category,
            errors = emptySet(),
            onNameChange = { entry = entry.copy(name = it) },
            onCategoryChange = { entry = entry.copy(category = it) },
        )
        Text(stringResource(Res.string.inventory_split_body), style = MaterialTheme.typography.titleSmall)
        val material = materials.find { it.id == entry.materialId }
        MaterialField(material, materials, isMissing = false) { entry = entry.copy(materialId = it.id) }
        DateField(
            label = stringResource(Res.string.inventory_manufacture_date),
            value = entry.manufactureDate,
            latest = latestDate,
            onValueChange = { entry = entry.copy(manufactureDate = it) },
            onClear = { entry = entry.copy(manufactureDate = null) },
        )
        LifetimeField(entry.lifetimeDays, material, isInvalid = !isValidDays(entry.lifetimeDays)) {
            entry = entry.copy(lifetimeDays = it)
        }
    }
}

@Composable
internal fun ReplacePartDialog(
    part: GearPart,
    today: LocalDate,
    canConfirm: Boolean,
    onConfirm: (Replacement) -> Unit,
    onDismiss: () -> Unit,
) {
    var replacement by rememberSaveableForm(
        Replacement(part.tagId.orEmpty(), firstUseDate = today, notes = part.notes.orEmpty()),
    )
    FormDialog(
        title = "${stringResource(Res.string.inventory_part_replace)}: ${part.name}",
        hint = stringResource(Res.string.inventory_part_replace_hint),
        confirmLabel = stringResource(Res.string.core_save),
        canConfirm = canConfirm && !replacement.isTagTooLong,
        onConfirm = { onConfirm(replacement) },
        onDismiss = onDismiss,
    ) {
        PartMarkFields(
            tagId = replacement.tagId,
            serial = replacement.manufacturerSerial,
            isTagTooLong = replacement.isTagTooLong,
            onTagChange = { replacement = replacement.copy(tagId = it) },
            onSerialChange = { replacement = replacement.copy(manufacturerSerial = it) },
        )
        DateField(
            label = stringResource(Res.string.inventory_manufacture_date),
            value = replacement.manufactureDate,
            latest = today,
            onValueChange = { replacement = replacement.copy(manufactureDate = it) },
            onClear = { replacement = replacement.copy(manufactureDate = null) },
        )
        DateField(
            label = stringResource(Res.string.inventory_first_use_date),
            value = replacement.firstUseDate,
            latest = today,
            onValueChange = { replacement = replacement.copy(firstUseDate = it) },
            onClear = { replacement = replacement.copy(firstUseDate = null) },
        )
        PartNotesField(replacement.notes) { replacement = replacement.copy(notes = it) }
    }
}

@Composable
private fun FormDialog(
    title: String,
    hint: String,
    confirmLabel: String,
    canConfirm: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    fields: @Composable ColumnScope.() -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(hint)
            fields()
        }
    },
    confirmButton = {
        TextButton(
            onClick = {
                onDismiss()
                onConfirm()
            },
            enabled = canConfirm,
        ) {
            Text(confirmLabel)
        }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.core_cancel)) } },
)

/** Android ends the app in the background, and turning the device starts the page again. */
@Composable
private inline fun <reified T : Any> rememberSaveableForm(initial: T): MutableState<T> =
    rememberSaveable(
        stateSaver = Saver(save = { GearJson.encodeToString(it) }, restore = { GearJson.decodeFromString<T>(it) }),
    ) { mutableStateOf(initial) }

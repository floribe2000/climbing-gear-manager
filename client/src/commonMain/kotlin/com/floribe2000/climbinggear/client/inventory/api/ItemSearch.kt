package com.floribe2000.climbinggear.client.inventory.api

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_clear
import com.floribe2000.climbinggear.client.resources.ic_close
import com.floribe2000.climbinggear.client.resources.ic_search
import com.floribe2000.climbinggear.client.resources.inventory_search
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.allTagIds
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Searches in the items of a list, see [matches]. */
@Composable
fun SearchField(
    query: String,
    onSearch: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onSearch,
        singleLine = true,
        placeholder = { Text(stringResource(Res.string.inventory_search)) },
        leadingIcon = { Icon(painterResource(Res.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onSearch("") }) {
                    Icon(painterResource(Res.drawable.ic_close), stringResource(Res.string.core_clear))
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Long enough that a short tag like 12 does not find every item with these digits in its serial number. */
private const val MIN_SERIAL_QUERY_LENGTH = 4

/**
 * Every word has to occur somewhere, so "petzl a1" finds the Petzl item with the tag A12. An item is also found by the
 * tags and serial numbers of its parts.
 */
fun GearItem.matches(query: String): Boolean {
    val texts = allTagIds + listOfNotNull(brand, model, name)
    val serials = listOfNotNull(manufacturerSerial) + parts.mapNotNull { it.manufacturerSerial }
    return query
        .split(' ')
        .filter { it.isNotBlank() }
        .all { word ->
            val searched = if (word.length < MIN_SERIAL_QUERY_LENGTH) texts else texts + serials
            searched.any { it.contains(word, ignoreCase = true) }
        }
}

/** An item that can be chosen, for example for a kit. */
@Composable
fun SelectableItem(
    row: ItemWithStatus,
    isSelected: Boolean,
    onToggle: () -> Unit,
) = ItemRow(
    row,
    Modifier.toggleable(isSelected, role = Role.Checkbox, onValueChange = { onToggle() }),
    leadingContent = { Checkbox(isSelected, onCheckedChange = null) },
)

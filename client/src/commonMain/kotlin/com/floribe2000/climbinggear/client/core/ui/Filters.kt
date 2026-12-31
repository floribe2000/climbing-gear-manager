package com.floribe2000.climbinggear.client.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_all
import com.floribe2000.climbinggear.client.resources.ic_expand
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A chip that narrows down a list to one of [options].
 *
 * @param label what is chosen, shown as long as [value] is null
 * @param onValueChange called with null when the user takes the choice back
 */
@Composable
fun <T : Any> FilterChoice(
    label: String,
    value: T?,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onValueChange: (T?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = value != null,
            onClick = { expanded = true },
            label = { Text(value?.let { optionLabel(it) } ?: label) },
            trailingIcon = { Icon(painterResource(Res.drawable.ic_expand), contentDescription = null) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            fun choose(option: T?) {
                onValueChange(option)
                expanded = false
            }
            DropdownMenuItem(text = { Text(stringResource(Res.string.core_all)) }, onClick = { choose(null) })
            options.forEach { option ->
                DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = { choose(option) })
            }
        }
    }
}

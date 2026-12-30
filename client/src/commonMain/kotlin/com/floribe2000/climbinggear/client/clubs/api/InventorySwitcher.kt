package com.floribe2000.climbinggear.client.clubs.api

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.clubs_own_gear
import com.floribe2000.climbinggear.client.resources.clubs_switch
import com.floribe2000.climbinggear.client.resources.ic_check
import com.floribe2000.climbinggear.client.resources.ic_expand
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The title of a list that shows one inventory. Members of a club can choose another one here.
 *
 * @param title shown to users without a club, who have nothing to choose
 */
@Composable
fun InventorySwitcher(title: String) {
    val inventories = koinInject<Inventories>()
    val clubs by inventories.clubs.collectAsStateWithLifecycle()
    val chosen by inventories.chosen.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    if (clubs.isEmpty()) return Text(title)
    val ownGear = stringResource(Res.string.clubs_own_gear)
    Box {
        Row(
            Modifier
                .clickable(
                    onClickLabel = stringResource(Res.string.clubs_switch),
                    role = Role.DropdownList,
                    onClick = { expanded = true },
                ).minimumInteractiveComponentSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                clubs.find { it.id == chosen.clubId }?.name ?: ownGear,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(painterResource(Res.drawable.ic_expand), contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (listOf(null to ownGear) + clubs.map { it.id to it.name }).forEach { (clubId, name) ->
                val isChosen = clubId == chosen.clubId
                DropdownMenuItem(
                    text = { Text(name) },
                    trailingIcon = {
                        if (isChosen) Icon(painterResource(Res.drawable.ic_check), contentDescription = null)
                    },
                    onClick = {
                        inventories.choose(clubId)
                        expanded = false
                    },
                    modifier = Modifier.semantics { selected = isChosen },
                )
            }
        }
    }
}

/** Remembers the choice of this session while Android has ended the app in the background. */
@Composable
fun KeepChosenInventory() {
    val inventories = koinInject<Inventories>()
    var clubId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(inventories) {
        clubId?.let(inventories::choose)
        inventories.chosen.collect { clubId = it.clubId }
    }
}

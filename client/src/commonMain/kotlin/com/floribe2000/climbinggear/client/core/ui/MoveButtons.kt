package com.floribe2000.climbinggear.client.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_move_down
import com.floribe2000.climbinggear.client.resources.core_move_up
import com.floribe2000.climbinggear.client.resources.ic_down
import com.floribe2000.climbinggear.client.resources.ic_up
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Changes the place of something in a list.
 *
 * @param name what a screen reader calls it
 * @param onMove called with -1 for up and 1 for down
 */
@Composable
fun MoveButtons(
    name: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (distance: Int) -> Unit,
) {
    Row {
        IconButton(onClick = { onMove(-1) }, enabled = canMoveUp) {
            Icon(painterResource(Res.drawable.ic_up), stringResource(Res.string.core_move_up, name))
        }
        IconButton(onClick = { onMove(1) }, enabled = canMoveDown) {
            Icon(painterResource(Res.drawable.ic_down), stringResource(Res.string.core_move_down, name))
        }
    }
}

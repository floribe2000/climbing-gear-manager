package com.floribe2000.climbinggear.client.core.ui

import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.ic_add
import org.jetbrains.compose.resources.painterResource

/** The main action of a list. */
@Composable
fun AddButton(
    label: String,
    onClick: () -> Unit,
) = ExtendedFloatingActionButton(
    onClick = onClick,
    icon = { Icon(painterResource(Res.drawable.ic_add), contentDescription = label) },
    text = { Text(label) },
)

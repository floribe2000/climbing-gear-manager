package com.floribe2000.climbinggear.client.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.core_loading
import com.floribe2000.climbinggear.client.resources.ic_add
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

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

/** Shown instead of content that has not arrived yet. */
@Composable
fun Loading() {
    Column(
        Modifier.fillMaxWidth().padding(48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(stringResource(Res.string.core_loading))
    }
}

/** Shown instead of a list. */
@Composable
fun Message(text: String) {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center)
    }
}

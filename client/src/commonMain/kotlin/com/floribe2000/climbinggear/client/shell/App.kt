package com.floribe2000.climbinggear.client.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.app_name
import org.jetbrains.compose.resources.stringResource

/** Root of the user interface, shared by the Android and the web app. */
@Composable
fun App() {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            Box(contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.app_name), style = MaterialTheme.typography.headlineMedium)
            }
        }
    }
}

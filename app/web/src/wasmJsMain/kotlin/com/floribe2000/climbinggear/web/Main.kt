package com.floribe2000.climbinggear.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.floribe2000.climbinggear.client.shell.App
import com.floribe2000.climbinggear.client.shell.openDatabase

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val database = openDatabase()
    ComposeViewport(viewportContainerId = "app") { App(database) }
}

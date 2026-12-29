package com.floribe2000.climbinggear.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.floribe2000.climbinggear.client.shell.AppConfig
import com.floribe2000.climbinggear.client.shell.WebApp
import kotlinx.browser.window

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val app = WebApp(config = AppConfig.ofWebApp(window.location.origin), versionName = "web")
    ComposeViewport(viewportContainerId = "app") { app.Content() }
}

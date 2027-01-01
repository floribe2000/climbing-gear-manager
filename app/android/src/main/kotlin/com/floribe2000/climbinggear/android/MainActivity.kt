package com.floribe2000.climbinggear.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.floribe2000.climbinggear.client.shell.App

class MainActivity : ComponentActivity() {
    private val app get() = (application as GearApplication).app

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        app.attach(this)
        // Not after a rotation, and not if the user opens the app again from the list of recent ones.
        val isFromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !isFromHistory) openPage(intent)
        setContent { App(app.container) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openPage(intent)
    }

    /** A reminder stores the address of the page that it leads to. */
    private fun openPage(intent: Intent) = intent.dataString?.let(app.container::open)

    // Only the login library waits for results, and it uses the new way to get them, which ends up here.
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        @Suppress("DEPRECATION")
        if (app.expectsActivityResult) super.onActivityResult(requestCode, resultCode, data)
    }
}

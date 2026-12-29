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
        setContent { App(app.container) }
    }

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

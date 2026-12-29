package com.floribe2000.climbinggear.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.floribe2000.climbinggear.client.shell.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = (application as GearApplication).app
        app.attach(this)
        setContent { App(app.container) }
    }
}

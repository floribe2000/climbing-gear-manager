package com.floribe2000.climbinggear.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.floribe2000.climbinggear.client.shell.App
import com.floribe2000.climbinggear.client.shell.openDatabase

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // There is no login yet, so there is no user id for the name of the database either.
        val database = openDatabase(this, userId = "local")
        setContent { App(database) }
    }
}

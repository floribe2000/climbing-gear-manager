package com.floribe2000.climbinggear.client.shell

import android.content.Context
import androidx.room3.Room

/** Every user has a separate file, so data of two accounts on one device never mixes. */
fun openDatabase(
    context: Context,
    userId: String,
): AppDatabase = Room.databaseBuilder<AppDatabase>(context.applicationContext, "gear-$userId.db").open()

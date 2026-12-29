package com.floribe2000.climbinggear.client.shell

import androidx.room3.Room

/** The JVM target exists for tests only. */
fun openDatabase(): AppDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>().open()

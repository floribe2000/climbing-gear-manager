package com.floribe2000.climbinggear.client.shell

import androidx.room3.Room

/** Nothing is stored in the browser: the database is empty at every start and filled by a pull. */
fun openDatabase(): AppDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>().open()

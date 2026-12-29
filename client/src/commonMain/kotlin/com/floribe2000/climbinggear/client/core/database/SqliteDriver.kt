package com.floribe2000.climbinggear.client.core.database

import androidx.sqlite.SQLiteDriver

/** SQLite for this platform. In the browser every database it opens is in memory. */
expect fun sqliteDriver(): SQLiteDriver

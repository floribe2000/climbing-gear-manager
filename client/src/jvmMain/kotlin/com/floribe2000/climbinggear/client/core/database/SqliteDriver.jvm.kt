package com.floribe2000.climbinggear.client.core.database

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

actual fun sqliteDriver(): SQLiteDriver = BundledSQLiteDriver()

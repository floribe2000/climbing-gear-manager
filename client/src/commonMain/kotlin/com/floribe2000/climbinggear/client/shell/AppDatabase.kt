package com.floribe2000.climbinggear.client.shell

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import com.floribe2000.climbinggear.client.core.database.OutboxEntity
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.database.SyncStateEntity
import com.floribe2000.climbinggear.client.core.database.sqliteDriver

/** The local database. Every slice adds its entities and DAOs here. */
@Database(entities = [SyncStateEntity::class, OutboxEntity::class], version = 1)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun syncDao(): SyncDao
}

/** Room generates the implementation. */
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

internal fun RoomDatabase.Builder<AppDatabase>.open(): AppDatabase = setDriver(sqliteDriver()).build()

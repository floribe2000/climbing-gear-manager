package com.floribe2000.climbinggear.client.shell

import androidx.room3.ColumnTypeConverters
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.withWriteTransaction
import com.floribe2000.climbinggear.client.core.database.Converters
import com.floribe2000.climbinggear.client.core.database.DeadLetterEntity
import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.database.OutboxEntity
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.database.SyncStateEntity
import com.floribe2000.climbinggear.client.core.database.sqliteDriver
import com.floribe2000.climbinggear.client.gearconfig.MaterialDao
import com.floribe2000.climbinggear.client.gearconfig.MaterialEntity
import com.floribe2000.climbinggear.client.inspections.InspectionConverters
import com.floribe2000.climbinggear.client.inspections.InspectionDao
import com.floribe2000.climbinggear.client.inspections.InspectionEntity
import com.floribe2000.climbinggear.client.inventory.GearItemDao
import com.floribe2000.climbinggear.client.inventory.GearItemEntity

/** The local database. Every slice adds its entities and DAOs here. */
@Database(
    entities = [
        SyncStateEntity::class,
        OutboxEntity::class,
        DeadLetterEntity::class,
        MaterialEntity::class,
        GearItemEntity::class,
        InspectionEntity::class,
    ],
    version = 1,
)
@ColumnTypeConverters(Converters::class, InspectionConverters::class)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase :
    RoomDatabase(),
    LocalTransactions {
    abstract fun syncDao(): SyncDao

    abstract fun materialDao(): MaterialDao

    abstract fun gearItemDao(): GearItemDao

    abstract fun inspectionDao(): InspectionDao

    override suspend fun <T> write(block: suspend () -> T): T = withWriteTransaction { block() }
}

/** Room generates the implementation. */
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

internal fun RoomDatabase.Builder<AppDatabase>.open(): AppDatabase = setDriver(sqliteDriver()).build()

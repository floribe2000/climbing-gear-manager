package com.floribe2000.climbinggear.client.shell

import androidx.room3.AutoMigration
import androidx.room3.ColumnTypeConverters
import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.withWriteTransaction
import com.floribe2000.climbinggear.client.account.UserSettingsDao
import com.floribe2000.climbinggear.client.account.UserSettingsEntity
import com.floribe2000.climbinggear.client.clubs.ClubDao
import com.floribe2000.climbinggear.client.clubs.ClubEntity
import com.floribe2000.climbinggear.client.clubs.ClubMembershipEntity
import com.floribe2000.climbinggear.client.core.database.ClubSyncStateEntity
import com.floribe2000.climbinggear.client.core.database.Converters
import com.floribe2000.climbinggear.client.core.database.DeadLetterEntity
import com.floribe2000.climbinggear.client.core.database.LocalTransactions
import com.floribe2000.climbinggear.client.core.database.OutboxEntity
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.database.SyncStateEntity
import com.floribe2000.climbinggear.client.core.database.sqliteDriver
import com.floribe2000.climbinggear.client.gearconfig.MaterialDao
import com.floribe2000.climbinggear.client.gearconfig.MaterialEntity
import com.floribe2000.climbinggear.client.gearconfig.QuestionConverters
import com.floribe2000.climbinggear.client.gearconfig.QuestionDao
import com.floribe2000.climbinggear.client.gearconfig.QuestionEntity
import com.floribe2000.climbinggear.client.inspections.InspectionConverters
import com.floribe2000.climbinggear.client.inspections.InspectionDao
import com.floribe2000.climbinggear.client.inspections.InspectionEntity
import com.floribe2000.climbinggear.client.inspections.SessionDao
import com.floribe2000.climbinggear.client.inspections.SessionEntity
import com.floribe2000.climbinggear.client.inventory.GearItemDao
import com.floribe2000.climbinggear.client.inventory.GearItemEntity
import com.floribe2000.climbinggear.client.inventory.GearPartConverters
import com.floribe2000.climbinggear.client.inventory.KitDao
import com.floribe2000.climbinggear.client.inventory.KitEntity

/**
 * The local database. Every slice adds its entities and DAOs here.
 *
 * A change needs a higher version and a migration, otherwise installed apps cannot open their database any more. The
 * tables may contain changes that were not sent yet, so no migration may drop the outbox.
 */
@Database(
    entities = [
        SyncStateEntity::class,
        OutboxEntity::class,
        DeadLetterEntity::class,
        MaterialEntity::class,
        GearItemEntity::class,
        InspectionEntity::class,
        KitEntity::class,
        ClubSyncStateEntity::class,
        ClubEntity::class,
        ClubMembershipEntity::class,
        UserSettingsEntity::class,
        QuestionEntity::class,
        SessionEntity::class,
    ],
    version = 8,
    autoMigrations = [
        // inventory: kits
        AutoMigration(from = 1, to = 2),
        // clubs
        AutoMigration(from = 2, to = 3),
        // account: settings
        AutoMigration(from = 3, to = 4),
        // inventory: serial numbers
        AutoMigration(from = 4, to = 5),
        // gearconfig: questions
        AutoMigration(from = 5, to = 6),
        // inspections: sessions
        AutoMigration(from = 6, to = 7),
        // inventory: parts
        AutoMigration(from = 7, to = 8),
    ],
)
@ColumnTypeConverters(
    Converters::class,
    GearPartConverters::class,
    InspectionConverters::class,
    QuestionConverters::class,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase :
    RoomDatabase(),
    LocalTransactions {
    abstract fun syncDao(): SyncDao

    abstract fun materialDao(): MaterialDao

    abstract fun questionDao(): QuestionDao

    abstract fun gearItemDao(): GearItemDao

    abstract fun inspectionDao(): InspectionDao

    abstract fun sessionDao(): SessionDao

    abstract fun kitDao(): KitDao

    abstract fun clubDao(): ClubDao

    abstract fun userSettingsDao(): UserSettingsDao

    override suspend fun <T> write(block: suspend () -> T): T = withWriteTransaction { block() }
}

/** Room generates the implementation. */
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

internal fun RoomDatabase.Builder<AppDatabase>.open(): AppDatabase = setDriver(sqliteDriver()).build()

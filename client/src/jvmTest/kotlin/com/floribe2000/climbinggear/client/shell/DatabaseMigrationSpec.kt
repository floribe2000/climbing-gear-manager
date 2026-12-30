package com.floribe2000.climbinggear.client.shell

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.floribe2000.climbinggear.core.sync.MutationOp
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldNotBeNull
import kotlinx.coroutines.flow.first
import kotlin.io.path.Path

/** Installed apps keep their data. Above all, changes that were not sent yet must survive every update. */
class DatabaseMigrationSpec :
    FunSpec({
        val newestVersion = 3

        test("a database of the first version can be opened") {
            val file = tempdir().toPath().resolve("gear.db")
            val helper =
                MigrationTestHelper(
                    schemaDirectoryPath = Path("schemas"),
                    databasePath = file,
                    driver = BundledSQLiteDriver(),
                    databaseClass = AppDatabase::class,
                )
            helper.createDatabase(version = 1).run {
                execSQL(
                    "INSERT INTO outbox (mutationId, entity, op, recordId, payloadJson, createdAt) " +
                        "VALUES ('m1', 'item', 'UPDATE', 'i1', '{}', '2026-12-29T10:00:00Z')",
                )
                execSQL(
                    "INSERT INTO item (id, ownerType, ownerId, tagId, category, materialId, attributes, condition, " +
                        "createdAt) VALUES ('i1', 'USER', 'u1', 'A1', 'ROPE', 'mat', '{}', 'GOOD', " +
                        "'2026-12-29T10:00:00Z')",
                )
                close()
            }

            helper.runMigrationsAndValidate(newestVersion).close()

            val database = Room.databaseBuilder<AppDatabase>(file.toString()).open()
            try {
                database
                    .syncDao()
                    .mutationsAfter(position = 0, limit = 10)
                    .map { it.op } shouldContainExactly listOf(MutationOp.UPDATE)
                database.gearItemDao().find("i1").shouldNotBeNull()
                database
                    .kitDao()
                    .all()
                    .first()
                    .shouldBeEmpty()
                database
                    .clubDao()
                    .joinedClubIds()
                    .shouldBeEmpty()
            } finally {
                database.close()
            }
        }
    })

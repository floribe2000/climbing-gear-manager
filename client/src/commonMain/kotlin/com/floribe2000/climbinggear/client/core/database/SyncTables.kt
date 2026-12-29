package com.floribe2000.climbinggear.client.core.database

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

/** The highest `serverSeq` this device has pulled. There is only one row. */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursor: Long,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

/**
 * A mutation that the server has not confirmed yet, see `core.sync.Mutation`.
 *
 * @property position the order in which the mutations were made and have to be sent
 * @property createdAt milliseconds since the epoch
 */
@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val position: Long = 0,
    val mutationId: String,
    val entity: String,
    val op: String,
    val recordId: String,
    val payloadJson: String,
    val baseUpdatedAt: String?,
    val createdAt: Long,
    val attempts: Int = 0,
    val lastError: String? = null,
)

@Dao
interface SyncDao {
    @Query("SELECT cursor FROM sync_state")
    suspend fun cursor(): Long?

    @Upsert
    suspend fun saveState(state: SyncStateEntity)

    @Query("SELECT * FROM outbox ORDER BY position")
    fun outbox(): Flow<List<OutboxEntity>>

    @Insert
    suspend fun enqueue(mutation: OutboxEntity)

    @Query("DELETE FROM outbox WHERE mutationId = :mutationId")
    suspend fun remove(mutationId: String)
}

package com.floribe2000.climbinggear.client.core.database

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.RejectionReason
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * How far this device has read the user's own changes from the server. There is only one row.
 *
 * @property cursor the highest `serverSeq` this device has pulled
 * @property appVersion the app version that pulled. Another version pulls everything again.
 * @property syncedAt when the last pull was completed, including those of the clubs
 */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursor: Long,
    val appVersion: String,
    val syncedAt: Instant? = null,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

/**
 * How far this device has read the changes of a club, see [SyncStateEntity]. The row exists as long as the device may
 * have records of the club.
 *
 * @property isComplete whether everything of the club has arrived at least once
 */
@Entity(tableName = "club_sync_state")
data class ClubSyncStateEntity(
    @PrimaryKey val clubId: String,
    val cursor: Long,
    val appVersion: String,
    val isComplete: Boolean,
)

/**
 * A mutation that the server has not confirmed yet, see `core.sync.Mutation`.
 *
 * @property position the order in which the mutations were made and have to be sent
 */
@Entity(tableName = "outbox", indices = [Index("mutationId", unique = true), Index("entity", "recordId")])
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val position: Long = 0,
    val mutationId: String,
    val entity: String,
    val op: MutationOp,
    val recordId: String,
    val payloadJson: String,
    val baseUpdatedAt: Instant?,
    val createdAt: Instant,
)

/** A mutation that the server refused. Kept until the user has seen it. */
@Entity(tableName = "dead_letter")
data class DeadLetterEntity(
    @PrimaryKey val mutationId: String,
    val entity: String,
    val op: MutationOp,
    val recordId: String,
    val payloadJson: String,
    val reason: RejectionReason,
    val rejectedAt: Instant,
)

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_state")
    suspend fun state(): SyncStateEntity?

    @Query("SELECT * FROM sync_state")
    fun observeState(): Flow<SyncStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveState(state: SyncStateEntity)

    @Query("UPDATE sync_state SET syncedAt = :syncedAt")
    suspend fun markSynced(syncedAt: Instant)

    @Query("SELECT * FROM club_sync_state WHERE clubId = :clubId")
    suspend fun clubState(clubId: String): ClubSyncStateEntity?

    @Query("SELECT clubId FROM club_sync_state")
    suspend fun syncedClubIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveClubState(state: ClubSyncStateEntity)

    @Query("DELETE FROM club_sync_state WHERE clubId = :clubId")
    suspend fun removeClubState(clubId: String)

    @Insert
    suspend fun enqueue(mutation: OutboxEntity)

    @Query("SELECT * FROM outbox WHERE position > :position ORDER BY position LIMIT :limit")
    suspend fun mutationsAfter(
        position: Long,
        limit: Int,
    ): List<OutboxEntity>

    @Query("SELECT * FROM outbox WHERE entity = :entity AND recordId = :recordId ORDER BY position")
    suspend fun pendingMutations(
        entity: String,
        recordId: String,
    ): List<OutboxEntity>

    @Query("SELECT COUNT(*) FROM outbox")
    fun pendingCount(): Flow<Int>

    @Query("SELECT MAX(position) FROM outbox")
    fun newestPosition(): Flow<Long?>

    @Query("DELETE FROM outbox WHERE mutationId = :mutationId")
    suspend fun remove(mutationId: String)

    @Query("UPDATE outbox SET baseUpdatedAt = :updatedAt WHERE entity = :entity AND recordId = :recordId")
    suspend fun rebase(
        entity: String,
        recordId: String,
        updatedAt: Instant,
    )

    @Query("UPDATE sync_state SET cursor = :cursor")
    suspend fun resetCursor(cursor: Long)

    @Query("UPDATE club_sync_state SET cursor = :cursor")
    suspend fun resetClubCursors(cursor: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addDeadLetter(mutation: DeadLetterEntity)

    @Query("SELECT * FROM dead_letter ORDER BY rejectedAt")
    fun deadLetters(): Flow<List<DeadLetterEntity>>

    @Query("SELECT COUNT(*) FROM dead_letter")
    fun deadLetterCount(): Flow<Int>

    @Query("DELETE FROM dead_letter")
    suspend fun clearDeadLetters()
}

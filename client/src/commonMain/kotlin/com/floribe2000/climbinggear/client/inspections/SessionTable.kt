package com.floribe2000.climbinggear.client.inspections

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.OwnerType
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * The local copy of an `InspectionSession`.
 *
 * @property serverUpdatedAt when the server last changed it, or null if it has never come from the server
 */
@Entity(tableName = "session")
data class SessionEntity(
    @PrimaryKey val id: String,
    val ownerType: OwnerType,
    val ownerId: String,
    val title: String,
    val startedAt: Instant,
    val finishedAt: Instant?,
    val itemIds: List<String>,
    val notes: String?,
    val createdAt: Instant,
    val serverUpdatedAt: Instant?,
)

@Dao
interface SessionDao {
    /** The newest one comes first. */
    @Query("SELECT * FROM session ORDER BY startedAt DESC, id")
    fun all(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM session WHERE id = :id")
    suspend fun find(id: String): SessionEntity?

    @Query("SELECT id FROM session WHERE ownerType = :ownerType AND ownerId = :ownerId")
    suspend fun ids(
        ownerType: OwnerType,
        ownerId: String,
    ): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(session: SessionEntity)

    @Query("UPDATE session SET serverUpdatedAt = :updatedAt WHERE id = :id")
    suspend fun confirm(
        id: String,
        updatedAt: Instant,
    )

    @Query("DELETE FROM session WHERE id = :id")
    suspend fun remove(id: String)
}

internal fun InspectionSession.toEntity(serverUpdatedAt: Instant?) =
    SessionEntity(
        id = id,
        ownerType = owner.type,
        ownerId = owner.id,
        title = title,
        startedAt = startedAt,
        finishedAt = finishedAt,
        itemIds = itemIds,
        notes = notes,
        createdAt = createdAt,
        serverUpdatedAt = serverUpdatedAt,
    )

internal fun SessionEntity.toSession() =
    InspectionSession(
        id = id,
        owner = OwnerRef(ownerType, ownerId),
        title = title,
        startedAt = startedAt,
        finishedAt = finishedAt,
        itemIds = itemIds,
        notes = notes,
        createdAt = createdAt,
        updatedAt = serverUpdatedAt ?: createdAt,
    )

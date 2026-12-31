package com.floribe2000.climbinggear.client.inventory

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.OwnerType
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * The local copy of a `Kit`.
 *
 * @property serverUpdatedAt when the server last changed the kit, or null if it has never come from the server
 */
@Entity(tableName = "kit")
data class KitEntity(
    @PrimaryKey val id: String,
    val ownerType: OwnerType,
    val ownerId: String,
    val name: String,
    val description: String?,
    val sortOrder: Int,
    val itemIds: List<String>,
    val createdAt: Instant,
    val serverUpdatedAt: Instant?,
)

@Dao
interface KitDao {
    @Query("SELECT * FROM kit ORDER BY sortOrder, name COLLATE NOCASE")
    fun all(): Flow<List<KitEntity>>

    @Query("SELECT * FROM kit WHERE id = :id")
    suspend fun find(id: String): KitEntity?

    @Query("SELECT id FROM kit WHERE ownerType = :ownerType AND ownerId = :ownerId")
    suspend fun ids(
        ownerType: OwnerType,
        ownerId: String,
    ): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(kit: KitEntity)

    @Query("UPDATE kit SET serverUpdatedAt = :updatedAt WHERE id = :id")
    suspend fun confirm(
        id: String,
        updatedAt: Instant,
    )

    @Query("DELETE FROM kit WHERE id = :id")
    suspend fun remove(id: String)
}

internal fun Kit.toEntity(serverUpdatedAt: Instant?) =
    KitEntity(
        id = id,
        ownerType = owner.type,
        ownerId = owner.id,
        name = name,
        description = description,
        sortOrder = sortOrder,
        itemIds = itemIds,
        createdAt = createdAt,
        serverUpdatedAt = serverUpdatedAt,
    )

internal fun KitEntity.toKit() =
    Kit(
        id = id,
        owner = OwnerRef(ownerType, ownerId),
        name = name,
        description = description,
        sortOrder = sortOrder,
        itemIds = itemIds,
        createdAt = createdAt,
        updatedAt = serverUpdatedAt ?: createdAt,
    )

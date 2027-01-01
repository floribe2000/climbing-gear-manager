package com.floribe2000.climbinggear.client.inventory

import androidx.room3.ColumnInfo
import androidx.room3.ColumnTypeConverter
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.OwnerType
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * The local copy of a `GearItem`.
 *
 * It has no `lastInspectionDate`, because that follows from the local copies of the inspections.
 *
 * @property serverUpdatedAt when the server last changed the item, or null if it has never come from the server
 */
@Entity(tableName = "item")
data class GearItemEntity(
    @PrimaryKey val id: String,
    val ownerType: OwnerType,
    val ownerId: String,
    val tagId: String,
    val category: Category,
    val materialId: String,
    val checkIntervalDaysOverride: Int?,
    val maxLifetimeFromManufactureDaysOverride: Int?,
    val brand: String?,
    val model: String?,
    val name: String?,
    val manufacturerSerial: String?,
    val attributes: Map<String, String>,
    val purchaseDate: LocalDate?,
    val manufactureDate: LocalDate?,
    val firstUseDate: LocalDate?,
    val condition: Condition,
    val notes: String?,
    val retiredAt: LocalDate?,
    val retiredReason: String?,
    @ColumnInfo(defaultValue = "[]") val parts: List<GearPart>,
    val createdAt: Instant,
    val serverUpdatedAt: Instant?,
)

object GearPartConverters {
    @ColumnTypeConverter
    fun partsToJson(parts: List<GearPart>): String = GearJson.encodeToString(parts)

    @ColumnTypeConverter
    fun jsonToParts(json: String): List<GearPart> = GearJson.decodeFromString(json)
}

@Dao
interface GearItemDao {
    @Query("SELECT * FROM item")
    fun all(): Flow<List<GearItemEntity>>

    @Query("SELECT * FROM item WHERE id = :id")
    suspend fun find(id: String): GearItemEntity?

    @Query("SELECT id FROM item WHERE ownerType = :ownerType AND ownerId = :ownerId")
    suspend fun ids(
        ownerType: OwnerType,
        ownerId: String,
    ): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(item: GearItemEntity)

    @Query("UPDATE item SET serverUpdatedAt = :updatedAt WHERE id = :id")
    suspend fun confirm(
        id: String,
        updatedAt: Instant,
    )

    @Query("DELETE FROM item WHERE id = :id")
    suspend fun remove(id: String)
}

internal fun GearItem.toEntity(serverUpdatedAt: Instant?) =
    GearItemEntity(
        id = id,
        ownerType = owner.type,
        ownerId = owner.id,
        tagId = tagId,
        category = category,
        materialId = materialId,
        checkIntervalDaysOverride = checkIntervalDaysOverride,
        maxLifetimeFromManufactureDaysOverride = maxLifetimeFromManufactureDaysOverride,
        brand = brand,
        model = model,
        name = name,
        manufacturerSerial = manufacturerSerial,
        attributes = attributes,
        purchaseDate = purchaseDate,
        manufactureDate = manufactureDate,
        firstUseDate = firstUseDate,
        condition = condition,
        notes = notes,
        retiredAt = retiredAt,
        retiredReason = retiredReason,
        parts = parts,
        createdAt = createdAt,
        serverUpdatedAt = serverUpdatedAt,
    )

internal fun GearItemEntity.toItem(lastInspectionDate: LocalDate?) =
    GearItem(
        id = id,
        owner = OwnerRef(ownerType, ownerId),
        tagId = tagId,
        category = category,
        materialId = materialId,
        checkIntervalDaysOverride = checkIntervalDaysOverride,
        maxLifetimeFromManufactureDaysOverride = maxLifetimeFromManufactureDaysOverride,
        brand = brand,
        model = model,
        name = name,
        manufacturerSerial = manufacturerSerial,
        attributes = attributes,
        purchaseDate = purchaseDate,
        manufactureDate = manufactureDate,
        firstUseDate = firstUseDate,
        condition = condition,
        lastInspectionDate = lastInspectionDate,
        notes = notes,
        retiredAt = retiredAt,
        retiredReason = retiredReason,
        parts = parts,
        createdAt = createdAt,
        updatedAt = serverUpdatedAt ?: createdAt,
    )

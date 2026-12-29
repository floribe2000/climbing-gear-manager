package com.floribe2000.climbinggear.client.gearconfig

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.floribe2000.climbinggear.contract.gearconfig.Material
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

@Entity(tableName = "material")
data class MaterialEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String?,
    val checkIntervalDays: Int,
    val wornCheckIntervalDays: Int?,
    val maxLifetimeFromManufactureDays: Int?,
    val maxLifetimeFromFirstUseDays: Int?,
    val sortOrder: Int,
    val archived: Boolean,
    val updatedAt: Instant,
)

@Dao
interface MaterialDao {
    @Query("SELECT * FROM material ORDER BY sortOrder, name")
    fun all(): Flow<List<MaterialEntity>>

    @Query("SELECT id FROM material")
    suspend fun ids(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(material: MaterialEntity)

    @Query("DELETE FROM material WHERE id = :id")
    suspend fun remove(id: String)
}

internal fun Material.toEntity() =
    MaterialEntity(
        id = id,
        name = name,
        description = description,
        checkIntervalDays = checkIntervalDays,
        wornCheckIntervalDays = wornCheckIntervalDays,
        maxLifetimeFromManufactureDays = maxLifetimeFromManufactureDays,
        maxLifetimeFromFirstUseDays = maxLifetimeFromFirstUseDays,
        sortOrder = sortOrder,
        archived = archived,
        updatedAt = updatedAt,
    )

internal fun MaterialEntity.toMaterial() =
    Material(
        id = id,
        name = name,
        description = description,
        checkIntervalDays = checkIntervalDays,
        wornCheckIntervalDays = wornCheckIntervalDays,
        maxLifetimeFromManufactureDays = maxLifetimeFromManufactureDays,
        maxLifetimeFromFirstUseDays = maxLifetimeFromFirstUseDays,
        sortOrder = sortOrder,
        archived = archived,
        updatedAt = updatedAt,
    )

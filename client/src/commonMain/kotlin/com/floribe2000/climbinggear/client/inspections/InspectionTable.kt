package com.floribe2000.climbinggear.client.inspections

import androidx.room3.ColumnTypeConverter
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.OwnerType
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/**
 * The local copy of an `Inspection`.
 *
 * @property serverUpdatedAt when the server last changed it, or null if it has never come from the server
 */
@Entity(tableName = "inspection", indices = [Index("itemId")])
data class InspectionEntity(
    @PrimaryKey val id: String,
    val ownerType: OwnerType,
    val ownerId: String,
    val itemId: String,
    val sessionId: String?,
    val inspectedAt: LocalDate,
    val inspectorId: String,
    val outcome: InspectionOutcome,
    val resultingCondition: Condition,
    val notes: String?,
    val answers: List<InspectionAnswer>,
    val createdAt: Instant,
    val serverUpdatedAt: Instant?,
)

object InspectionConverters {
    @ColumnTypeConverter
    fun answersToJson(answers: List<InspectionAnswer>): String = GearJson.encodeToString(answers)

    @ColumnTypeConverter
    fun jsonToAnswers(json: String): List<InspectionAnswer> = GearJson.decodeFromString(json)
}

data class LastInspection(
    val itemId: String,
    val lastDate: LocalDate,
)

@Dao
interface InspectionDao {
    @Query("SELECT itemId, MAX(inspectedAt) AS lastDate FROM inspection GROUP BY itemId")
    fun lastInspections(): Flow<List<LastInspection>>

    @Query("SELECT MAX(inspectedAt) FROM inspection WHERE itemId = :itemId")
    suspend fun lastInspectionDate(itemId: String): LocalDate?

    @Query("SELECT * FROM inspection")
    fun all(): Flow<List<InspectionEntity>>

    @Query("SELECT * FROM inspection WHERE itemId = :itemId ORDER BY inspectedAt DESC, createdAt DESC")
    fun ofItem(itemId: String): Flow<List<InspectionEntity>>

    @Query("SELECT * FROM inspection WHERE itemId = :itemId")
    suspend fun allOfItem(itemId: String): List<InspectionEntity>

    @Query("SELECT * FROM inspection WHERE id = :id")
    suspend fun find(id: String): InspectionEntity?

    @Query("SELECT id FROM inspection WHERE ownerType = :ownerType AND ownerId = :ownerId")
    suspend fun ids(
        ownerType: OwnerType,
        ownerId: String,
    ): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(inspection: InspectionEntity)

    @Query("UPDATE inspection SET serverUpdatedAt = :updatedAt WHERE id = :id")
    suspend fun confirm(
        id: String,
        updatedAt: Instant,
    )

    @Query("DELETE FROM inspection WHERE id = :id")
    suspend fun remove(id: String)
}

internal fun Inspection.toEntity(serverUpdatedAt: Instant?) =
    InspectionEntity(
        id = id,
        ownerType = owner.type,
        ownerId = owner.id,
        itemId = itemId,
        sessionId = sessionId,
        inspectedAt = inspectedAt,
        inspectorId = inspectorId,
        outcome = outcome,
        resultingCondition = resultingCondition,
        notes = notes,
        answers = answers,
        createdAt = createdAt,
        serverUpdatedAt = serverUpdatedAt,
    )

internal fun InspectionEntity.toInspection() =
    Inspection(
        id = id,
        owner = OwnerRef(ownerType, ownerId),
        itemId = itemId,
        sessionId = sessionId,
        inspectedAt = inspectedAt,
        inspectorId = inspectorId,
        outcome = outcome,
        resultingCondition = resultingCondition,
        notes = notes,
        answers = answers,
        createdAt = createdAt,
        updatedAt = serverUpdatedAt ?: createdAt,
    )

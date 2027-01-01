package com.floribe2000.climbinggear.client.gearconfig

import androidx.room3.ColumnTypeConverter
import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

@Entity(tableName = "question")
data class QuestionEntity(
    @PrimaryKey val id: String,
    val category: Category,
    val text: LocalizedText,
    val helpText: LocalizedText?,
    val type: QuestionType,
    val choices: List<QuestionChoice>,
    val failAnswer: Boolean?,
    val sortOrder: Int,
    val archived: Boolean,
    val updatedAt: Instant,
)

object QuestionConverters {
    @ColumnTypeConverter
    fun textToJson(text: LocalizedText?): String? = text?.let { GearJson.encodeToString(it) }

    @ColumnTypeConverter
    fun jsonToText(json: String?): LocalizedText? = json?.let { GearJson.decodeFromString(it) }

    @ColumnTypeConverter
    fun choicesToJson(choices: List<QuestionChoice>): String = GearJson.encodeToString(choices)

    @ColumnTypeConverter
    fun jsonToChoices(json: String): List<QuestionChoice> = GearJson.decodeFromString(json)
}

@Dao
interface QuestionDao {
    @Query("SELECT * FROM question ORDER BY sortOrder, id")
    fun all(): Flow<List<QuestionEntity>>

    @Query("SELECT id FROM question")
    suspend fun ids(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(question: QuestionEntity)

    @Query("DELETE FROM question WHERE id = :id")
    suspend fun remove(id: String)
}

internal fun ChecklistQuestion.toEntity() =
    QuestionEntity(
        id = id,
        category = category,
        text = text,
        helpText = helpText,
        type = type,
        choices = choices,
        failAnswer = failAnswer,
        sortOrder = sortOrder,
        archived = archived,
        updatedAt = updatedAt,
    )

internal fun QuestionEntity.toQuestion() =
    ChecklistQuestion(
        id = id,
        category = category,
        text = text,
        helpText = helpText,
        type = type,
        choices = choices,
        failAnswer = failAnswer,
        sortOrder = sortOrder,
        archived = archived,
        updatedAt = updatedAt,
    )

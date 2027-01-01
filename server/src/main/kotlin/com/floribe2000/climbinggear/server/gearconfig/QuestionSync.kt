package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.server.core.sync.SyncHandler
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.json.jsonb

internal object QuestionsTable : GlobalSyncTable<ChecklistQuestion>("checklist_questions") {
    private const val ENUM_LENGTH = 50

    private val category = enumerationByName<Category>("category", ENUM_LENGTH)
    private val textEn = text("text_en")
    private val textDe = text("text_de")
    private val helpEn = text("help_en").nullable()
    private val helpDe = text("help_de").nullable()
    private val type = enumerationByName<QuestionType>("type", ENUM_LENGTH)
    private val choices = jsonb<List<QuestionChoice>>("choices", GearJson)
    private val failAnswer = bool("fail_answer").nullable()
    private val sortOrder = integer("sort_order")
    private val archived = bool("archived")

    override fun toRecord(row: ResultRow) =
        ChecklistQuestion(
            id = row[id].toString(),
            category = row[category],
            text = LocalizedText(en = row[textEn], de = row[textDe]),
            helpText = row[helpEn]?.let { en -> row[helpDe]?.let { de -> LocalizedText(en, de) } },
            type = row[type],
            choices = row[choices],
            failAnswer = row[failAnswer],
            sortOrder = row[sortOrder],
            archived = row[archived],
            updatedAt = row[updatedAt],
            deletedAt = row[deletedAt],
        )

    override fun setColumns(
        row: UpdateBuilder<*>,
        record: ChecklistQuestion,
    ) {
        row[category] = record.category
        row[textEn] = record.text.en
        row[textDe] = record.text.de
        row[helpEn] = record.helpText?.en
        row[helpDe] = record.helpText?.de
        row[type] = record.type
        row[choices] = record.choices
        row[failAnswer] = record.failAnswer
        row[sortOrder] = record.sortOrder
        row[archived] = record.archived
    }
}

/** The questions of a check. Like materials, clients can only read them, and the first ones come with the schema. */
class QuestionSync :
    SyncHandler<ChecklistQuestion>(ChecklistQuestion.ENTITY, ChecklistQuestion.serializer(), QuestionsTable)

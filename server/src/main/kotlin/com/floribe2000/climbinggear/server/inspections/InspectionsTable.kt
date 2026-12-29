package com.floribe2000.climbinggear.server.inspections

import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.datetime.date
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.json.jsonb
import kotlin.uuid.Uuid

internal object InspectionsTable : OwnedSyncTable<Inspection>("inspections") {
    private const val ENUM_LENGTH = 50

    private val itemId = uuid("item_id")
    private val sessionId = uuid("session_id").nullable()
    private val inspectedAt = date("inspected_at")
    private val inspectorId = uuid("inspector_id")
    private val outcome = enumerationByName<InspectionOutcome>("outcome", ENUM_LENGTH)
    private val resultingCondition = enumerationByName<Condition>("resulting_condition", ENUM_LENGTH)
    private val notes = text("notes").nullable()
    private val answers = jsonb<List<InspectionAnswer>>("answers", GearJson)

    fun ofItem(item: String): List<Inspection> = selectAll().where { itemId eq Uuid.parse(item) }.map(::toRecord)

    override fun toRecord(row: ResultRow) =
        Inspection(
            id = row[id].toString(),
            owner = ownerOf(row),
            itemId = row[itemId].toString(),
            sessionId = row[sessionId]?.toString(),
            inspectedAt = row[inspectedAt],
            inspectorId = row[inspectorId].toString(),
            outcome = row[outcome],
            resultingCondition = row[resultingCondition],
            notes = row[notes],
            answers = row[answers],
            createdAt = row[createdAt],
            updatedAt = row[updatedAt],
            deletedAt = row[deletedAt],
        )

    override fun setColumns(
        row: UpdateBuilder<*>,
        record: Inspection,
    ) {
        row[itemId] = Uuid.parse(record.itemId)
        row[sessionId] = record.sessionId?.let(Uuid::parse)
        row[inspectedAt] = record.inspectedAt
        row[inspectorId] = Uuid.parse(record.inspectorId)
        row[outcome] = record.outcome
        row[resultingCondition] = record.resultingCondition
        row[notes] = record.notes
        row[answers] = record.answers
    }
}

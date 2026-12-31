package com.floribe2000.climbinggear.server.inspections

import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.server.core.database.instant
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.json.jsonb

internal object SessionsTable : OwnedSyncTable<InspectionSession>("inspection_sessions") {
    private val title = text("title")
    private val startedAt = instant("started_at")
    private val finishedAt = instant("finished_at").nullable()
    private val itemIds = jsonb<List<String>>("item_ids", GearJson)
    private val notes = text("notes").nullable()

    override fun toRecord(row: ResultRow) =
        InspectionSession(
            id = row[id].toString(),
            owner = ownerOf(row),
            title = row[title],
            startedAt = row[startedAt],
            finishedAt = row[finishedAt],
            itemIds = row[itemIds],
            notes = row[notes],
            createdAt = row[createdAt],
            updatedAt = row[updatedAt],
            deletedAt = row[deletedAt],
        )

    override fun setColumns(
        row: UpdateBuilder<*>,
        record: InspectionSession,
    ) {
        row[title] = record.title
        row[startedAt] = record.startedAt
        row[finishedAt] = record.finishedAt
        row[itemIds] = record.itemIds
        row[notes] = record.notes
    }
}

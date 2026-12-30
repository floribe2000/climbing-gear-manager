package com.floribe2000.climbinggear.server.inventory

import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.json.jsonb

internal object KitsTable : OwnedSyncTable<Kit>("kits") {
    private val name = text("name")
    private val description = text("description").nullable()
    private val sortOrder = integer("sort_order")
    private val itemIds = jsonb<List<String>>("item_ids", GearJson)

    override fun toRecord(row: ResultRow) =
        Kit(
            id = row[id].toString(),
            owner = ownerOf(row),
            name = row[name],
            description = row[description],
            sortOrder = row[sortOrder],
            itemIds = row[itemIds],
            createdAt = row[createdAt],
            updatedAt = row[updatedAt],
            deletedAt = row[deletedAt],
        )

    override fun setColumns(
        row: UpdateBuilder<*>,
        record: Kit,
    ) {
        row[name] = record.name
        row[description] = record.description
        row[sortOrder] = record.sortOrder
        row[itemIds] = record.itemIds
    }
}

package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.OwnerType
import com.floribe2000.climbinggear.server.core.sync.SyncHandler
import com.floribe2000.climbinggear.server.core.sync.SyncTable
import com.floribe2000.climbinggear.server.gearconfig.api.Materials
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder

internal object MaterialsTable : SyncTable<Material>("materials") {
    private val name = text("name")
    private val description = text("description").nullable()
    private val checkIntervalDays = integer("check_interval_days")
    private val wornCheckIntervalDays = integer("worn_check_interval_days").nullable()
    private val maxLifetimeFromManufactureDays = integer("max_lifetime_from_manufacture_days").nullable()
    private val maxLifetimeFromFirstUseDays = integer("max_lifetime_from_first_use_days").nullable()
    private val sortOrder = integer("sort_order")
    private val archived = bool("archived")

    /** Everybody gets them together with their own records, so not again with every club. */
    override fun visibleTo(owner: OwnerRef): Op<Boolean> = if (owner.type == OwnerType.USER) Op.TRUE else Op.FALSE

    override fun toRecord(row: ResultRow) =
        Material(
            id = row[id].toString(),
            name = row[name],
            description = row[description],
            checkIntervalDays = row[checkIntervalDays],
            wornCheckIntervalDays = row[wornCheckIntervalDays],
            maxLifetimeFromManufactureDays = row[maxLifetimeFromManufactureDays],
            maxLifetimeFromFirstUseDays = row[maxLifetimeFromFirstUseDays],
            sortOrder = row[sortOrder],
            archived = row[archived],
            updatedAt = row[updatedAt],
            deletedAt = row[deletedAt],
        )

    override fun setColumns(
        row: UpdateBuilder<*>,
        record: Material,
    ) {
        row[name] = record.name
        row[description] = record.description
        row[checkIntervalDays] = record.checkIntervalDays
        row[wornCheckIntervalDays] = record.wornCheckIntervalDays
        row[maxLifetimeFromManufactureDays] = record.maxLifetimeFromManufactureDays
        row[maxLifetimeFromFirstUseDays] = record.maxLifetimeFromFirstUseDays
        row[sortOrder] = record.sortOrder
        row[archived] = record.archived
    }
}

/**
 * Materials are the same for everybody. Clients can only read them; admins change them through
 * [GearConfigAdministration]. The first ones come with the database schema.
 */
class MaterialSync :
    SyncHandler<Material>(Material.ENTITY, Material.serializer(), MaterialsTable),
    Materials {
    override fun exists(materialId: String): Boolean = table.find(materialId) != null
}

package com.floribe2000.climbinggear.server.inventory

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.datetime.date
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.json.jsonb
import kotlin.uuid.Uuid

internal object GearItemsTable : OwnedSyncTable<GearItem>("gear_items") {
    private const val ENUM_LENGTH = 50

    private val tagId = text("tag_id")
    private val category = enumerationByName<Category>("category", ENUM_LENGTH)
    private val materialId = uuid("material_id")
    private val checkIntervalDaysOverride = integer("check_interval_days_override").nullable()
    private val maxLifetimeFromManufactureDaysOverride =
        integer("max_lifetime_from_manufacture_days_override").nullable()
    private val brand = text("brand").nullable()
    private val model = text("model").nullable()
    private val name = text("name").nullable()
    private val manufacturerSerial = text("manufacturer_serial").nullable()
    private val attributes = jsonb<Map<String, String>>("attributes", GearJson)
    private val purchaseDate = date("purchase_date").nullable()
    private val manufactureDate = date("manufacture_date").nullable()
    private val firstUseDate = date("first_use_date").nullable()
    private val condition = enumerationByName<Condition>("condition", ENUM_LENGTH)
    private val lastInspectionDate = date("last_inspection_date").nullable()
    private val notes = text("notes").nullable()
    private val retiredAt = date("retired_at").nullable()
    private val retiredReason = text("retired_reason").nullable()
    private val parts = jsonb<List<GearPart>>("parts", GearJson)

    /** Whether one of the items belongs to somebody else. Items that do not exist belong to nobody. */
    fun anyBelongsToOthers(
        owner: OwnerRef,
        itemIds: Collection<String>,
    ): Boolean =
        itemIds.isNotEmpty() &&
            !select(id)
                .where { not(visibleTo(owner)) and (id inList itemIds.map(Uuid::parse)) }
                .empty()

    override fun toRecord(row: ResultRow) =
        GearItem(
            id = row[id].toString(),
            owner = ownerOf(row),
            tagId = row[tagId],
            category = row[category],
            materialId = row[materialId].toString(),
            checkIntervalDaysOverride = row[checkIntervalDaysOverride],
            maxLifetimeFromManufactureDaysOverride = row[maxLifetimeFromManufactureDaysOverride],
            brand = row[brand],
            model = row[model],
            name = row[name],
            manufacturerSerial = row[manufacturerSerial],
            attributes = row[attributes],
            purchaseDate = row[purchaseDate],
            manufactureDate = row[manufactureDate],
            firstUseDate = row[firstUseDate],
            condition = row[condition],
            lastInspectionDate = row[lastInspectionDate],
            notes = row[notes],
            retiredAt = row[retiredAt],
            retiredReason = row[retiredReason],
            parts = row[parts],
            createdAt = row[createdAt],
            updatedAt = row[updatedAt],
            deletedAt = row[deletedAt],
        )

    override fun setColumns(
        row: UpdateBuilder<*>,
        record: GearItem,
    ) {
        row[tagId] = record.tagId
        row[category] = record.category
        row[materialId] = Uuid.parse(record.materialId)
        row[checkIntervalDaysOverride] = record.checkIntervalDaysOverride
        row[maxLifetimeFromManufactureDaysOverride] = record.maxLifetimeFromManufactureDaysOverride
        row[brand] = record.brand
        row[model] = record.model
        row[name] = record.name
        row[manufacturerSerial] = record.manufacturerSerial
        row[attributes] = record.attributes
        row[purchaseDate] = record.purchaseDate
        row[manufactureDate] = record.manufactureDate
        row[firstUseDate] = record.firstUseDate
        row[condition] = record.condition
        row[lastInspectionDate] = record.lastInspectionDate
        row[notes] = record.notes
        row[retiredAt] = record.retiredAt
        row[retiredReason] = record.retiredReason
        row[parts] = record.parts
    }
}

package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.OwnedRecord
import com.floribe2000.climbinggear.core.sync.SyncEntity
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * One physical piece of gear.
 *
 * @property tagId the id printed on the tag, normalised with [TagIds.normalise]. Two items may carry the same id; the
 * app points this out but nothing forbids it, because two offline devices can create the same tag.
 * @property checkIntervalDaysOverride wins over the material, for manufacturer rules and gear of mixed materials
 * @property maxLifetimeFromManufactureDaysOverride wins over the material, see [checkIntervalDaysOverride]
 * @property name optional label chosen by the user
 * @property manufacturerSerial the serial number that the manufacturer gave this single piece, exactly as printed. It
 * exists next to the [tagId] and does not replace it.
 * @property attributes facts that depend on the category, see [AttributeSchema]
 * @property condition changed by the user in the editor, or by an inspection, see `InspectionRules.apply`
 * @property lastInspectionDate set by the server from the newest inspection; never sent by clients
 */
@Serializable
data class GearItem(
    override val id: String,
    override val owner: OwnerRef,
    val tagId: String,
    val category: Category,
    val materialId: String,
    val checkIntervalDaysOverride: Int? = null,
    val maxLifetimeFromManufactureDaysOverride: Int? = null,
    val brand: String? = null,
    val model: String? = null,
    val name: String? = null,
    val manufacturerSerial: String? = null,
    val attributes: Map<String, String> = emptyMap(),
    val purchaseDate: LocalDate? = null,
    val manufactureDate: LocalDate? = null,
    val firstUseDate: LocalDate? = null,
    val condition: Condition,
    val lastInspectionDate: LocalDate? = null,
    val notes: String? = null,
    val retiredAt: LocalDate? = null,
    val retiredReason: String? = null,
    override val createdAt: Instant,
    override val updatedAt: Instant,
    override val deletedAt: Instant? = null,
) : OwnedRecord {
    companion object {
        val ENTITY = SyncEntity("item", serverManaged = setOf("lastInspectionDate"))
    }
}

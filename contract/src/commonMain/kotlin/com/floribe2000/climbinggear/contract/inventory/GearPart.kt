package com.floribe2000.climbinggear.contract.inventory

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * Something that belongs to an item but ages on its own, for example the sling of a belay device. It is stored with
 * the item and has no condition or checks of its own.
 *
 * An app replaces the whole list when it changes a part. So it would delete a field that it does not know, and a new
 * one needs a higher `minClientVersion`.
 *
 * @property tagId the id printed on the tag, if the part has one of its own. Like [GearItem.tagId] otherwise.
 * @property manufacturerSerial like [GearItem.manufacturerSerial]
 * @property category decides which questions apply to the part
 * @property manufactureDate null if it is not known. The date of the item is never used instead.
 * @property firstUseDate like [manufactureDate]
 * @property maxLifetimeFromManufactureDaysOverride wins over the material, like the one of the item
 */
@Serializable
data class GearPart(
    val id: String,
    val name: String,
    val category: Category,
    val materialId: String,
    val tagId: String? = null,
    val manufacturerSerial: String? = null,
    val manufactureDate: LocalDate? = null,
    val firstUseDate: LocalDate? = null,
    val maxLifetimeFromManufactureDaysOverride: Int? = null,
    val notes: String? = null,
)

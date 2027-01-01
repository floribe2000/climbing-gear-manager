package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearPart
import com.floribe2000.climbinggear.core.Ids
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** What the user has entered for one part of an item, valid or not. */
@Serializable
data class PartForm(
    val id: String,
    val name: String = "",
    val category: Category? = null,
    val materialId: String? = null,
    val manufactureDate: LocalDate? = null,
    val firstUseDate: LocalDate? = null,
    val lifetimeDays: String = "",
    val notes: String = "",
) {
    /** The input fields already limit the length of the texts. */
    val errors: Set<PartFormError>
        get() =
            buildSet {
                if (name.isBlank()) add(PartFormError.NAME_MISSING)
                // The server refuses a changed list with a category that this app version does not know.
                if (category == null || category == Category.UNKNOWN) add(PartFormError.CATEGORY_MISSING)
                if (materialId == null) add(PartFormError.MATERIAL_MISSING)
                if (!isValidDays(lifetimeDays)) add(PartFormError.LIFETIME_INVALID)
            }

    /** Only possible without [errors]. */
    fun toPart() =
        GearPart(
            id = id,
            name = name.trim(),
            category = requireNotNull(category),
            materialId = requireNotNull(materialId),
            manufactureDate = manufactureDate,
            firstUseDate = firstUseDate,
            maxLifetimeFromManufactureDaysOverride = lifetimeDays.trim().toIntOrNull(),
            notes = notes.trim().ifEmpty { null },
        )
}

enum class PartFormError {
    NAME_MISSING,
    CATEGORY_MISSING,
    MATERIAL_MISSING,
    LIFETIME_INVALID,
}

internal fun GearPart.toForm() =
    PartForm(
        id = id,
        name = name,
        category = category,
        materialId = materialId,
        manufactureDate = manufactureDate,
        firstUseDate = firstUseDate,
        lifetimeDays = maxLifetimeFromManufactureDaysOverride?.toString().orEmpty(),
        notes = notes.orEmpty(),
    )

/** For another item of the same kind. Dates and notes are left out, like those of the item. */
internal fun GearPart.toFormOfCopy() =
    PartForm(
        id = Ids.new(),
        name = name,
        category = category.takeIf { it != Category.UNKNOWN },
        materialId = materialId,
        lifetimeDays = maxLifetimeFromManufactureDaysOverride?.toString().orEmpty(),
    )

/** Most parts are as old as the item, so its dates are a good start. The user sees them and can correct them. */
internal fun ItemForm.withNewPart(): ItemForm =
    copy(parts = parts + PartForm(Ids.new(), manufactureDate = manufactureDate, firstUseDate = firstUseDate))

internal fun ItemForm.withChangedPart(
    id: String,
    change: (PartForm) -> PartForm,
): ItemForm = copy(parts = parts.map { if (it.id == id) change(it) else it })

/** Changes nothing if there is no such place. */
internal fun ItemForm.withMovedPart(
    id: String,
    distance: Int,
): ItemForm {
    val index = parts.indexOfFirst { it.id == id }
    if (index < 0 || index + distance !in parts.indices) return this
    return copy(parts = parts.toMutableList().apply { add(index + distance, removeAt(index)) })
}

/** Whether the entry ages. Then it may describe a part, see [EntryAsPart]. */
internal fun ItemForm.isLimited(material: Material?): Boolean =
    lifetimeDays.isNotBlank() ||
        material?.maxLifetimeFromManufactureDays != null ||
        material?.maxLifetimeFromFirstUseDays != null

/**
 * Turns an entry that describes the part that ages first, for example the sling of a belay device, into an entry with
 * this part. This is how such gear was entered before there were parts.
 *
 * @property name of the new part, like [category]. Everything else about it is already in the entry.
 * @property materialId of the item without the part, like [manufactureDate] and [lifetimeDays]
 */
@Serializable
internal data class EntryAsPart(
    val name: String = "",
    val category: Category? = null,
    val materialId: String? = null,
    val manufactureDate: LocalDate? = null,
    val lifetimeDays: String = "",
) {
    val isComplete: Boolean
        get() = name.isNotBlank() && category != null && materialId != null && isValidDays(lifetimeDays)

    fun applyTo(form: ItemForm): ItemForm {
        val part =
            PartForm(
                id = Ids.new(),
                name = name,
                category = category,
                materialId = form.materialId,
                manufactureDate = form.manufactureDate,
                firstUseDate = form.firstUseDate,
                lifetimeDays = form.lifetimeDays,
            )
        return form.copy(
            materialId = materialId,
            manufactureDate = manufactureDate,
            lifetimeDays = lifetimeDays,
            parts = form.parts + part,
        )
    }
}

/** What has to be known about a new part that takes the place of an old one. */
@Serializable
data class Replacement(
    val manufactureDate: LocalDate? = null,
    val firstUseDate: LocalDate?,
    val notes: String,
)

/**
 * Puts a new piece in the place of the part with [partId].
 *
 * It gets an id of its own, because what was answered about the old one in a check does not apply to it.
 */
internal fun GearItem.withReplacedPart(
    partId: String,
    replacement: Replacement,
): GearItem =
    copy(
        parts =
            parts.map {
                if (it.id == partId) {
                    it.copy(
                        id = Ids.new(),
                        manufactureDate = replacement.manufactureDate,
                        firstUseDate = replacement.firstUseDate,
                        notes = replacement.notes.trim().ifEmpty { null },
                    )
                } else {
                    it
                }
            },
    )

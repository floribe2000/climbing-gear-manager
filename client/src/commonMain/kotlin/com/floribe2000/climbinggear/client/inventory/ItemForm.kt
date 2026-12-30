package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.GearItemRules
import com.floribe2000.climbinggear.contract.inventory.TagIds
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** What the user has entered in the editor, valid or not. */
@Serializable
data class ItemForm(
    val tagId: String = "",
    val category: Category? = null,
    val materialId: String? = null,
    val brand: String = "",
    val model: String = "",
    val name: String = "",
    val manufactureDate: LocalDate? = null,
    val purchaseDate: LocalDate? = null,
    val firstUseDate: LocalDate? = null,
    val condition: Condition = Condition.GOOD,
    val notes: String = "",
) {
    /** What prevents saving. The input fields already limit the length of the other texts. */
    fun errors(): Set<ItemFormError> =
        buildSet {
            val tag = TagIds.normalise(tagId)
            if (tag.isEmpty()) add(ItemFormError.TAG_MISSING)
            if (tag.length > GearItemRules.MAX_TAG_ID_LENGTH) add(ItemFormError.TAG_INVALID)
            if (category == null) add(ItemFormError.CATEGORY_MISSING)
            if (materialId == null) add(ItemFormError.MATERIAL_MISSING)
        }

    /** Creates a new item. Only possible without [errors]. */
    fun toNewItem(
        owner: OwnerRef,
        now: Instant,
        today: LocalDate,
    ): GearItem {
        val item =
            GearItem(
                id = Ids.new(),
                owner = owner,
                tagId = "",
                category = requireNotNull(category),
                materialId = requireNotNull(materialId),
                condition = condition,
                createdAt = now,
                updatedAt = now,
            )
        return applyTo(item, initial = ItemForm(), today)
    }

    /**
     * Puts the entered values into [item].
     *
     * Fields that are the same as in [initial] keep the value of [item], because it may have been changed by a
     * synchronisation or an inspection while the editor was open.
     */
    fun applyTo(
        item: GearItem,
        initial: ItemForm,
        today: LocalDate,
    ): GearItem {
        fun <T> edited(
            field: (ItemForm) -> T,
            current: T,
        ): T = if (field(this) == field(initial)) current else field(this)

        fun text(
            field: (ItemForm) -> String,
            current: String?,
        ): String? = if (field(this) == field(initial)) current else field(this).trim().ifEmpty { null }

        val newCondition = edited(ItemForm::condition, item.condition)
        val isRetired = newCondition == Condition.RETIRED
        return item.copy(
            tagId = if (tagId == initial.tagId) item.tagId else TagIds.normalise(tagId),
            category = edited(ItemForm::category, item.category) ?: item.category,
            materialId = edited(ItemForm::materialId, item.materialId) ?: item.materialId,
            brand = text(ItemForm::brand, item.brand),
            model = text(ItemForm::model, item.model),
            name = text(ItemForm::name, item.name),
            manufactureDate = edited(ItemForm::manufactureDate, item.manufactureDate),
            purchaseDate = edited(ItemForm::purchaseDate, item.purchaseDate),
            firstUseDate = edited(ItemForm::firstUseDate, item.firstUseDate),
            condition = newCondition,
            retiredAt = if (isRetired) item.retiredAt ?: today else null,
            retiredReason = item.retiredReason.takeIf { isRetired },
            notes = text(ItemForm::notes, item.notes),
        )
    }
}

/** For another item of the same kind. What differs from piece to piece is left out: tag, dates, condition and notes. */
internal fun GearItem.toFormOfCopy() =
    ItemForm(
        category = category.takeIf { it != Category.UNKNOWN },
        materialId = materialId,
        brand = brand.orEmpty(),
        model = model.orEmpty(),
        name = name.orEmpty(),
    )

enum class ItemFormError { TAG_MISSING, TAG_INVALID, CATEGORY_MISSING, MATERIAL_MISSING }

internal fun GearItem.toForm() =
    ItemForm(
        tagId = tagId,
        category = category,
        materialId = materialId,
        brand = brand.orEmpty(),
        model = model.orEmpty(),
        name = name.orEmpty(),
        manufactureDate = manufactureDate,
        purchaseDate = purchaseDate,
        firstUseDate = firstUseDate,
        condition = condition,
        notes = notes.orEmpty(),
    )

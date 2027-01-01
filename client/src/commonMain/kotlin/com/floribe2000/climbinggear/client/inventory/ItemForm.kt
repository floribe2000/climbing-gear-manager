package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.contract.inventory.AttributeSchema
import com.floribe2000.climbinggear.contract.inventory.AttributeSpec
import com.floribe2000.climbinggear.contract.inventory.AttributeType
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

/**
 * What the user has entered in the editor, valid or not.
 *
 * @property count how many items to create, with consecutive tag ids. Only used for new items.
 * @property manufacturerSerial belongs to a single piece, so it is not used if several items are created
 * @property parts as a whole, because the last change of the list wins
 * @property attributes by [AttributeSpec.key]. Also has those that belong to another category.
 */
@Serializable
data class ItemForm(
    val tagId: String = "",
    val count: String = "1",
    val category: Category? = null,
    val materialId: String? = null,
    val brand: String = "",
    val model: String = "",
    val name: String = "",
    val manufacturerSerial: String = "",
    val attributes: Map<String, String> = emptyMap(),
    val manufactureDate: LocalDate? = null,
    val purchaseDate: LocalDate? = null,
    val firstUseDate: LocalDate? = null,
    val condition: Condition = Condition.GOOD,
    val retiredAt: LocalDate? = null,
    val retiredReason: String = "",
    val checkIntervalDays: String = "",
    val lifetimeDays: String = "",
    val notes: String = "",
    val parts: List<PartForm> = emptyList(),
) {
    /**
     * What prevents saving. The input fields already limit the length of the other texts.
     *
     * @param initial the form before the user changed anything. Values that are the same as before are not reported,
     * because a newer app version may have entered them.
     */
    fun errors(initial: ItemForm = ItemForm()): Set<ItemFormError> =
        buildSet {
            addAll(tagErrors(initial))
            if (parsedCount == null) add(ItemFormError.COUNT_INVALID)
            if (category == null) add(ItemFormError.CATEGORY_MISSING)
            if (materialId == null) add(ItemFormError.MATERIAL_MISSING)
            if (checkIntervalDays != initial.checkIntervalDays && !isValidDays(checkIntervalDays)) {
                add(ItemFormError.CHECK_INTERVAL_INVALID)
            }
            if (lifetimeDays != initial.lifetimeDays && !isValidDays(lifetimeDays)) add(ItemFormError.LIFETIME_INVALID)
            if (invalidAttributes(initial).isNotEmpty()) add(ItemFormError.ATTRIBUTE_INVALID)
            if (partErrors(initial).isNotEmpty()) add(ItemFormError.PART_INVALID)
        }

    private fun tagErrors(initial: ItemForm): Set<ItemFormError> =
        buildSet {
            val isEmpty = TagIds.normalise(tagId).isEmpty()
            if (isEmpty) add(ItemFormError.TAG_MISSING)
            if (!isEmpty && tagIds() == null) add(ItemFormError.TAG_WITHOUT_NUMBER)
            if (tagId != initial.tagId && tagIds().orEmpty().any { it.length > GearItemRules.MAX_TAG_ID_LENGTH }) {
                add(ItemFormError.TAG_TOO_LONG)
            }
        }

    /** What prevents saving the parts, by the id of the part. */
    fun partErrors(initial: ItemForm = ItemForm()): Map<String, Set<PartFormError>> {
        if (parts == initial.parts) return emptyMap()
        // Several new items do not get the tags of the parts, so their fields are hidden.
        val ignored = if (isForSeveralItems) setOf(PartFormError.TAG_TOO_LONG) else emptySet()
        return parts.associate { it.id to it.errors - ignored }.filterValues { it.isNotEmpty() }
    }

    /** Without text the attribute is the same as one that was never entered. */
    fun withAttribute(
        key: String,
        text: String,
    ): ItemForm = copy(attributes = if (text.isEmpty()) attributes - key else attributes + (key to text))

    /** The keys of all attributes whose value has to be corrected. */
    fun invalidAttributes(initial: ItemForm = ItemForm()): Set<String> =
        editedAttributes(initial).mapNotNullTo(mutableSetOf()) { (spec, value) ->
            spec.key.takeIf { value.isNotEmpty() && !spec.type.accepts(value) }
        }

    /** The tag ids of the new items. Null if there are several, but the id has no number that could count up. */
    fun tagIds(): List<String>? {
        val count = parsedCount ?: 1
        return if (count == 1) listOf(TagIds.normalise(tagId)) else TagIds.sequence(tagId, count)
    }

    /** Whether a valid count above one is entered, even if the tag is still missing. */
    val isForSeveralItems: Boolean get() = (parsedCount ?: 1) > 1

    private val parsedCount: Int? get() = count.trim().toIntOrNull()?.takeIf { it in 1..MAX_COUNT }

    /**
     * The attributes of the chosen category that the user has changed. Numbers may be typed with a comma.
     *
     * If the category was changed as well, its attributes are checked even if they are the same as before.
     */
    private fun editedAttributes(initial: ItemForm): Map<AttributeSpec, String> =
        category
            ?.let(AttributeSchema::forCategory)
            .orEmpty()
            .filter { category != initial.category || attributes[it.key] != initial.attributes[it.key] }
            .associateWith { spec ->
                val text = attributes[spec.key].orEmpty().trim()
                if (spec.type is AttributeType.Decimal) text.replace(',', '.') else text
            }

    /** Creates the new items. Only possible without [errors]. */
    fun toNewItems(
        owner: OwnerRef,
        now: Instant,
        today: LocalDate,
    ): List<GearItem> {
        val item =
            GearItem(
                id = "",
                owner = owner,
                tagId = "",
                category = requireNotNull(category),
                materialId = requireNotNull(materialId),
                condition = condition,
                createdAt = now,
                updatedAt = now,
            )
        val prototype = applyTo(item, initial = ItemForm(), today)
        val serial = prototype.manufacturerSerial.takeUnless { isForSeveralItems }
        return requireNotNull(tagIds()).map {
            prototype.copy(
                id = Ids.new(),
                tagId = it,
                manufacturerSerial = serial,
                parts =
                    prototype.parts.map { part ->
                        val own = if (isForSeveralItems) part.copy(tagId = null, manufacturerSerial = null) else part
                        own.copy(id = Ids.new())
                    },
            )
        }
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

        fun days(
            field: (ItemForm) -> String,
            current: Int?,
        ): Int? = if (field(this) == field(initial)) current else field(this).trim().toIntOrNull()

        val newCondition = edited(ItemForm::condition, item.condition)
        val isRetired = newCondition == Condition.RETIRED
        return item.copy(
            tagId = if (tagId == initial.tagId) item.tagId else TagIds.normalise(tagId),
            category = edited(ItemForm::category, item.category) ?: item.category,
            materialId = edited(ItemForm::materialId, item.materialId) ?: item.materialId,
            brand = text(ItemForm::brand, item.brand),
            model = text(ItemForm::model, item.model),
            name = text(ItemForm::name, item.name),
            manufacturerSerial = text(ItemForm::manufacturerSerial, item.manufacturerSerial),
            attributes = applyAttributes(item.attributes, initial),
            manufactureDate = edited(ItemForm::manufactureDate, item.manufactureDate),
            purchaseDate = edited(ItemForm::purchaseDate, item.purchaseDate),
            firstUseDate = edited(ItemForm::firstUseDate, item.firstUseDate),
            condition = newCondition,
            retiredAt = if (isRetired) edited(ItemForm::retiredAt, item.retiredAt) ?: today else null,
            retiredReason = if (isRetired) text(ItemForm::retiredReason, item.retiredReason) else null,
            checkIntervalDaysOverride = days(ItemForm::checkIntervalDays, item.checkIntervalDaysOverride),
            maxLifetimeFromManufactureDaysOverride =
                days(ItemForm::lifetimeDays, item.maxLifetimeFromManufactureDaysOverride),
            notes = text(ItemForm::notes, item.notes),
            parts = if (parts == initial.parts) item.parts else parts.map { it.toPart() },
        )
    }

    /** Attributes of other categories stay, so that nothing is lost if the category is changed by mistake. */
    private fun applyAttributes(
        current: Map<String, String>,
        initial: ItemForm,
    ): Map<String, String> {
        val (emptied, entered) =
            editedAttributes(initial)
                .map { (spec, value) -> spec.key to value }
                .filter { (key) -> attributes[key] != initial.attributes[key] }
                .partition { (_, value) -> value.isEmpty() }
        return current - emptied.map { it.first }.toSet() + entered
    }

    companion object {
        /** More identical items than anybody buys at once; a typing error must not fill the list. */
        const val MAX_COUNT = 100
    }
}

/**
 * For another item of the same kind. What differs from piece to piece is left out: tag, serial number, dates,
 * condition and notes, also of the parts.
 *
 * Attributes that this app version does not know, or that belong to another category, are not saved with the copy.
 */
internal fun GearItem.toFormOfCopy() =
    ItemForm(
        category = category.takeIf { it != Category.UNKNOWN },
        materialId = materialId,
        brand = brand.orEmpty(),
        model = model.orEmpty(),
        name = name.orEmpty(),
        attributes = attributes,
        checkIntervalDays = checkIntervalDaysOverride?.toString().orEmpty(),
        lifetimeDays = maxLifetimeFromManufactureDaysOverride?.toString().orEmpty(),
        parts = parts.map { it.toFormOfCopy() },
    )

/** Without a text the rule of the material applies. */
internal fun isValidDays(text: String): Boolean =
    text.isBlank() || text.trim().toIntOrNull()?.let { it in 1..GearItemRules.MAX_DAYS } ?: false

enum class ItemFormError {
    TAG_MISSING,
    TAG_TOO_LONG,

    /** Several items need consecutive ids, but the first one contains no number. */
    TAG_WITHOUT_NUMBER,
    COUNT_INVALID,
    CATEGORY_MISSING,
    MATERIAL_MISSING,
    ATTRIBUTE_INVALID,
    CHECK_INTERVAL_INVALID,
    LIFETIME_INVALID,

    /** See [ItemForm.partErrors]. */
    PART_INVALID,
}

internal fun GearItem.toForm() =
    ItemForm(
        tagId = tagId,
        category = category,
        materialId = materialId,
        brand = brand.orEmpty(),
        model = model.orEmpty(),
        name = name.orEmpty(),
        manufacturerSerial = manufacturerSerial.orEmpty(),
        attributes = attributes,
        manufactureDate = manufactureDate,
        purchaseDate = purchaseDate,
        firstUseDate = firstUseDate,
        condition = condition,
        retiredAt = retiredAt,
        retiredReason = retiredReason.orEmpty(),
        checkIntervalDays = checkIntervalDaysOverride?.toString().orEmpty(),
        lifetimeDays = maxLifetimeFromManufactureDaysOverride?.toString().orEmpty(),
        notes = notes.orEmpty(),
        parts = parts.map { it.toForm() },
    )

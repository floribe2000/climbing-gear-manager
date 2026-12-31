package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.contract.inventory.KitRules
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** What the user has entered in the editor, valid or not. The input fields already limit the length of the texts. */
@Serializable
data class KitForm(
    val name: String = "",
    val description: String = "",
    val itemIds: List<String> = emptyList(),
) {
    val isNameMissing: Boolean get() = name.isBlank()
    val hasTooManyItems: Boolean get() = itemIds.size > KitRules.MAX_ITEMS
    val isValid: Boolean get() = !isNameMissing && !hasTooManyItems

    /** Adds the item at the end, or removes it. */
    fun toggle(itemId: String): KitForm = copy(itemIds = if (itemId in itemIds) itemIds - itemId else itemIds + itemId)

    /** Adds all that are not in the kit yet. */
    fun addAll(ids: List<String>): KitForm = copy(itemIds = (itemIds + ids).distinct())

    /** Only possible if the form [isValid]. */
    fun toNewKit(
        owner: OwnerRef,
        now: Instant,
    ): Kit = applyTo(Kit(Ids.new(), owner, name = "", createdAt = now, updatedAt = now), initial = KitForm())

    /**
     * Puts the entered values into [kit].
     *
     * What is the same as in [initial] stays as it is in [kit], because a synchronisation may have changed it while the
     * editor was open. For the same reason items are added and removed one by one.
     */
    fun applyTo(
        kit: Kit,
        initial: KitForm,
    ): Kit {
        val removed = initial.itemIds.toSet() - itemIds.toSet()
        val added = itemIds - initial.itemIds.toSet() - kit.itemIds.toSet()
        return kit.copy(
            name = if (name == initial.name) kit.name else name.trim(),
            description =
                if (description ==
                    initial.description
                ) {
                    kit.description
                } else {
                    description.trim().ifEmpty { null }
                },
            itemIds = kit.itemIds - removed + added,
        )
    }
}

internal fun Kit.toForm() = KitForm(name = name, description = description.orEmpty(), itemIds = itemIds)

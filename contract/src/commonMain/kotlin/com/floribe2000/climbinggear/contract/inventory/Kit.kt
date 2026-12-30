package com.floribe2000.climbinggear.contract.inventory

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.OwnedRecord
import com.floribe2000.climbinggear.core.sync.SyncEntity
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * A named list of items, for example "Alpine rack".
 *
 * @property itemIds in the order in which the user added them. May contain items that have been deleted since or were
 * refused by the server; they are skipped when the kit is shown.
 */
@Serializable
data class Kit(
    override val id: String,
    override val owner: OwnerRef,
    val name: String,
    val description: String? = null,
    val sortOrder: Int = 0,
    val itemIds: List<String> = emptyList(),
    override val createdAt: Instant,
    override val updatedAt: Instant,
    override val deletedAt: Instant? = null,
) : OwnedRecord {
    companion object {
        val ENTITY = SyncEntity("kit")
    }
}

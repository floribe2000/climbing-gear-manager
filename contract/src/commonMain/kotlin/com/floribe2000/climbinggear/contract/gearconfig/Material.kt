package com.floribe2000.climbinggear.contract.gearconfig

import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.core.sync.SyncRecord
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * What an item is made of, and what follows from that. Global: maintained by admins, readable by everybody.
 *
 * @property wornCheckIntervalDays interval for worn items; null means half of [checkIntervalDays]
 * @property maxLifetimeFromManufactureDays null means unlimited, for example for metal
 * @property maxLifetimeFromFirstUseDays additional limit that some manufacturers give
 * @property archived cannot be chosen for new items, but existing items keep it
 */
@Serializable
data class Material(
    override val id: String,
    val name: String,
    val description: String? = null,
    val checkIntervalDays: Int = DEFAULT_CHECK_INTERVAL_DAYS,
    val wornCheckIntervalDays: Int? = null,
    val maxLifetimeFromManufactureDays: Int? = null,
    val maxLifetimeFromFirstUseDays: Int? = null,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    override val updatedAt: Instant,
    override val deletedAt: Instant? = null,
) : SyncRecord {
    companion object {
        const val DEFAULT_CHECK_INTERVAL_DAYS = 365
        val ENTITY = SyncEntity("material")
    }
}

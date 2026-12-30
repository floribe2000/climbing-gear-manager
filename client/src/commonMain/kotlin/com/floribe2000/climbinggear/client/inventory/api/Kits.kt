package com.floribe2000.climbinggear.client.inventory.api

import com.floribe2000.climbinggear.contract.inventory.Kit
import kotlinx.coroutines.flow.Flow

/** What other slices may do with kits. */
interface Kits {
    /** All kits, sorted for display. */
    fun kits(): Flow<List<Kit>>
}

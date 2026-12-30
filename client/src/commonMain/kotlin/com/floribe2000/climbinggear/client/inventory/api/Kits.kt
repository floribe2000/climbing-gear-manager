package com.floribe2000.climbinggear.client.inventory.api

import com.floribe2000.climbinggear.contract.inventory.Kit
import kotlinx.coroutines.flow.Flow

/** What other slices may do with kits. */
interface Kits {
    /** The kits of the user and of all clubs, sorted for display. */
    fun allKits(): Flow<List<Kit>>
}

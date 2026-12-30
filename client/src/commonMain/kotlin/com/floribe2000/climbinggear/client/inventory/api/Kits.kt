package com.floribe2000.climbinggear.client.inventory.api

import com.floribe2000.climbinggear.contract.inventory.Kit
import kotlinx.coroutines.flow.Flow

/** What other slices may do with kits. */
interface Kits {
    /** The kits of the chosen inventory, see `Inventories.chosen`, sorted for display. */
    fun kits(): Flow<List<Kit>>

    /** Like [kits], but of the user and of all clubs together. */
    fun allKits(): Flow<List<Kit>>
}

package com.floribe2000.climbinggear.client.clubs.api

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.flow.StateFlow

/** The gear of a club that the signed-in user belongs to. */
data class ClubInventory(
    val id: String,
    val name: String,
)

/** Which inventories the user can see, and which one the lists show at the moment. */
interface Inventories {
    /** Sorted by name. Empty for most users. */
    val clubs: StateFlow<List<ClubInventory>>

    /** The user or one of [clubs]. Goes back to the user as soon as the chosen club is gone. */
    val chosen: StateFlow<OwnerRef>

    /** Like [clubs], which are empty until they are loaded from the database. */
    suspend fun loadClubs(): List<ClubInventory>

    /** @param clubId null for the user's own gear */
    fun choose(clubId: String?)
}

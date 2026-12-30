package com.floribe2000.climbinggear.client.core.sync

/** Tells the synchronisation which clubs have to be pulled. */
fun interface JoinedClubs {
    /** The ids of the clubs that the user belongs to, as far as this device knows. */
    suspend fun clubIds(): Set<String>
}

package com.floribe2000.climbinggear.server.gearconfig.api

/** What other slices may ask about materials. */
interface Materials {
    /** Needs a running transaction. */
    fun exists(materialId: String): Boolean
}

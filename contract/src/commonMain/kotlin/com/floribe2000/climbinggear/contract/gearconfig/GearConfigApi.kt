package com.floribe2000.climbinggear.contract.gearconfig

import kotlinx.serialization.Serializable

/** How an admin changes what is the same for everybody. Reading it is part of the synchronisation. */
object GearConfigApi {
    /**
     * `PUT` takes a [MaterialList] and saves all of its materials or none. New ones are created. The answer has the
     * materials as they are stored, or status 400 if one of them has [MaterialRules.problems]. Materials that are not
     * in the list stay as they are. If two admins change the same material, the later change wins as a whole.
     */
    const val ADMIN_MATERIALS_PATH = "/api/v1/admin/materials"
}

@Serializable
data class MaterialList(
    val materials: List<Material>,
) {
    companion object {
        const val MAX_SIZE = 500
    }
}

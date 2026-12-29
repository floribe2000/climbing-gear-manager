package com.floribe2000.climbinggear.client.gearconfig.api

import com.floribe2000.climbinggear.contract.gearconfig.Material
import kotlinx.coroutines.flow.Flow

interface MaterialQueries {
    /** All materials in the order chosen by the admins, including archived ones that old items may still use. */
    fun materials(): Flow<List<Material>>
}

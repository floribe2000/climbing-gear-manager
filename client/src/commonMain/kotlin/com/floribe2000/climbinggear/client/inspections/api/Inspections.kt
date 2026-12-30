package com.floribe2000.climbinggear.client.inspections.api

import com.floribe2000.climbinggear.contract.inspections.Inspection
import kotlinx.coroutines.flow.Flow

/** What other slices may do with inspections. */
interface Inspections {
    /** All inspections, including those that are not synchronised yet. */
    fun inspections(): Flow<List<Inspection>>
}

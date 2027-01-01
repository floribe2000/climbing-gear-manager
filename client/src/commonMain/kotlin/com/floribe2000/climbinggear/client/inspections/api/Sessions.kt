package com.floribe2000.climbinggear.client.inspections.api

import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import kotlinx.coroutines.flow.Flow

/** What other slices may do with sessions. */
interface Sessions {
    /** All sessions of the user and of all clubs together, the newest first. */
    fun sessions(): Flow<List<InspectionSession>>
}

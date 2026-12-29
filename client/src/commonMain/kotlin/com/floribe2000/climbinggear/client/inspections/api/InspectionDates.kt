package com.floribe2000.climbinggear.client.inspections.api

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** When items were last inspected, including inspections that are not synchronised yet. */
interface InspectionDates {
    /** By item id. Items that were never inspected are missing. */
    fun lastInspectionDates(): Flow<Map<String, LocalDate>>

    suspend fun lastInspectionDate(itemId: String): LocalDate?
}

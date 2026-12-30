package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.inspections.api.InspectionDates
import com.floribe2000.climbinggear.client.inspections.api.Inspections
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

fun inspectionsModule() =
    module {
        single<InspectionDates> { LocalInspectionDates(get()) }
        single { InspectionRepository(get(), get(), get(), get(), get()) } bind Inspections::class
        single { InspectionSyncHandler(get()) } bind SyncHandler::class
        viewModel { (itemId: String) -> InspectionsViewModel(itemId, get(), get(), get(), get()) }
    }

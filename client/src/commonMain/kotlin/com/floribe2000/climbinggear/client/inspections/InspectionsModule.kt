package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.inspections.api.CheckRoute
import com.floribe2000.climbinggear.client.inspections.api.InspectionDates
import com.floribe2000.climbinggear.client.inspections.api.Inspections
import com.floribe2000.climbinggear.client.inspections.api.Sessions
import com.floribe2000.climbinggear.client.inspections.api.StartSessionRoute
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

fun inspectionsModule() =
    module {
        single<InspectionDates> { LocalInspectionDates(get()) }
        single { InspectionRepository(get(), get(), get(), get(), get()) } bind Inspections::class
        single { InspectionSyncHandler(get()) } bind SyncHandler::class
        single { SessionRepository(get(), get(), get()) } bind Sessions::class
        single { SessionSyncHandler(get()) } bind SyncHandler::class
        viewModel { (itemId: String) -> InspectionsViewModel(itemId, get(), get(), get(), get()) }
        viewModel { (inspectionId: String) ->
            InspectionDetailViewModel(inspectionId, get(), get(), get(), get(), get())
        }
        viewModel { SessionListViewModel(get(), get(), get(), get(), get(), get()) }
        viewModel { (sessionId: String) -> SessionDetailViewModel(sessionId, get(), get(), get(), get(), get()) }
        viewModel { params ->
            StartSessionViewModel(
                params.get<StartSessionRoute>(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
                get(),
            )
        }
        viewModel { params ->
            CheckViewModel(params.get<CheckRoute>(), get(), get(), get(), get(), get(), get(), get(), get())
        }
    }

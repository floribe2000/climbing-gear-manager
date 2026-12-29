package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import org.koin.dsl.bind
import org.koin.dsl.module

fun gearConfigModule() =
    module {
        single<MaterialQueries> { GearConfigRepository(get()) }
        single { MaterialSyncHandler(get()) } bind SyncHandler::class
    }

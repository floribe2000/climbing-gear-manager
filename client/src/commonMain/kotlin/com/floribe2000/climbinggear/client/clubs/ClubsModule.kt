package com.floribe2000.climbinggear.client.clubs

import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.sync.JoinedClubs
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

fun clubsModule() =
    module {
        single<Inventories> { LocalInventories(get(), get(), get()) }
        single { ClubSyncHandler(get()) } bind SyncHandler::class
        single { ClubMembershipSyncHandler(get()) } binds arrayOf(SyncHandler::class, JoinedClubs::class)
        single { ClubAdminClient(get()) }
        viewModel { ClubAdminViewModel(get(), get<SyncEngine>()::requestSync, get()) }
    }

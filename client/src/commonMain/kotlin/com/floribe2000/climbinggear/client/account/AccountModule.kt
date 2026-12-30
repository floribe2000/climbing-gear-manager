package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.account.api.Settings
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

fun accountModule() =
    module {
        single { UserSettingsRepository(get(), get(), get()) } bind Settings::class
        single { UserSettingsSyncHandler(get()) } bind SyncHandler::class
        viewModel { SettingsViewModel(get(), get(), get()) }
        viewModel { AccountViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
    }

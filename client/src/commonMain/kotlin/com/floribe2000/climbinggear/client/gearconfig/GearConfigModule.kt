package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionQueries
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module

fun gearConfigModule() =
    module {
        single { GearConfigRepository(get(), get(), get(), get()) } binds
            arrayOf(MaterialQueries::class, QuestionQueries::class)
        single { MaterialSyncHandler(get()) } bind SyncHandler::class
        single { QuestionSyncHandler(get()) } bind SyncHandler::class
        viewModel { MaterialListViewModel(get(), get(), get()) }
        viewModel { params -> MaterialEditorViewModel(params.getOrNull<String>(), get(), get(), get()) }
        viewModel { QuestionCategoriesViewModel(get(), get(), get()) }
        viewModel { params -> QuestionListViewModel(params.get(), get(), get(), get()) }
        viewModel { params -> QuestionEditorViewModel(params.get(), get(), get(), get()) }
    }

package com.floribe2000.climbinggear.client.export

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun exportModule() =
    module {
        viewModel { ExportViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    }

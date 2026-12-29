package com.floribe2000.climbinggear.client.account

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val accountModule =
    module {
        viewModel { AccountViewModel(get(), get(), get(), get(), get(), get(), get()) }
    }

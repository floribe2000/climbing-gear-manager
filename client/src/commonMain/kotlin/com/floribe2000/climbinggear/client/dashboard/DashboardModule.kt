package com.floribe2000.climbinggear.client.dashboard

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun dashboardModule() = module { viewModel { DashboardViewModel(get(), get(), get(), get()) } }

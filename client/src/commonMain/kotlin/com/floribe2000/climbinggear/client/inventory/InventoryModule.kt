package com.floribe2000.climbinggear.client.inventory

import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.client.inventory.api.Inventory
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import com.floribe2000.climbinggear.client.inventory.api.KitEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.Kits
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

fun inventoryModule() =
    module {
        single { InventoryRepository(get(), get(), get(), get(), get()) } bind Inventory::class
        single { GearItemSyncHandler(get()) } bind SyncHandler::class
        single { KitRepository(get(), get(), get(), get()) } bind Kits::class
        single { KitSyncHandler(get()) } bind SyncHandler::class
        single<ItemStatuses> { LocalItemStatuses(get(), get(), get()) }
        viewModel { ItemListViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
        viewModel { (itemId: String) -> ItemDetailViewModel(itemId, get(), get(), get(), get(), get(), get()) }
        viewModel { params ->
            ItemEditorViewModel(params.get<ItemEditorRoute>(), get(), get(), get(), get(), get(), get(), get(), get())
        }
        viewModel { KitListViewModel(get(), get(), get(), get(), get(), get(), get()) }
        viewModel { (kitId: String) -> KitDetailViewModel(kitId, get(), get(), get(), get(), get(), get()) }
        viewModel { params ->
            KitEditorViewModel(
                params.get<KitEditorRoute>(),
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
    }

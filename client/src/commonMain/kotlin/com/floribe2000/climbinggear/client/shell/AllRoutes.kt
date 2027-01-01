package com.floribe2000.climbinggear.client.shell

import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.account.api.AccountRoutes
import com.floribe2000.climbinggear.client.clubs.api.ClubRoutes
import com.floribe2000.climbinggear.client.dashboard.api.DashboardRoutes
import com.floribe2000.climbinggear.client.gearconfig.api.GearConfigRoutes
import com.floribe2000.climbinggear.client.inspections.api.InspectionRoutes
import com.floribe2000.climbinggear.client.inventory.api.InventoryRoutes
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclassesOfSealed

/** Outside of the JVM, nothing finds the routes without this. */
@OptIn(ExperimentalSerializationApi::class)
internal val allRoutes =
    SerializersModule {
        polymorphic(NavKey::class) {
            subclassesOfSealed<AccountRoutes>()
            subclassesOfSealed<ClubRoutes>()
            subclassesOfSealed<DashboardRoutes>()
            subclassesOfSealed<GearConfigRoutes>()
            subclassesOfSealed<InspectionRoutes>()
            subclassesOfSealed<InventoryRoutes>()
        }
    }

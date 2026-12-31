package com.floribe2000.climbinggear.client.dashboard.api

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.floribe2000.climbinggear.client.dashboard.DashboardScreen
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemRoute
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What needs the user's attention. The first page of the app. */
@Serializable
@SerialName("dashboard")
data object DashboardRoute

/** @param actions further buttons at the top */
fun NavGraphBuilder.dashboardGraph(
    navigation: NavController,
    actions: @Composable () -> Unit,
) {
    composable<DashboardRoute> {
        DashboardScreen(
            onOpenItem = { navigation.navigate(ItemRoute(it)) },
            onAddItem = { clubId -> navigation.navigate(ItemEditorRoute(clubId = clubId)) },
            actions = actions,
        )
    }
}

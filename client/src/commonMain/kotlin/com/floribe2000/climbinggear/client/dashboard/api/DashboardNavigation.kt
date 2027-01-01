package com.floribe2000.climbinggear.client.dashboard.api

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.floribe2000.climbinggear.client.dashboard.DashboardScreen
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.ListWithItemDetails
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What needs the user's attention. The first page of the app.
 *
 * @property status name of the [DerivedStatus] to show first, or null for everything. The user can change it on the page.
 */
@Serializable
@SerialName("dashboard")
data class DashboardRoute(
    val status: String? = null,
)

/** @param actions further buttons at the top */
fun NavGraphBuilder.dashboardGraph(
    navigation: NavController,
    actions: @Composable () -> Unit,
) {
    composable<DashboardRoute> { entry ->
        val status = entry.toRoute<DashboardRoute>().status
        ListWithItemDetails(navigation) { selected, open ->
            DashboardScreen(
                selected,
                initialStatus = DerivedStatus.entries.find { it.name == status },
                onOpenItem = open,
                onAddItem = { clubId -> navigation.navigate(ItemEditorRoute(clubId = clubId)) },
                actions = actions,
            )
        }
    }
}

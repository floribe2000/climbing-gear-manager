package com.floribe2000.climbinggear.client.dashboard.api

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import com.floribe2000.climbinggear.client.dashboard.DashboardScreen
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.client.inventory.api.ListWithItemDetails
import com.floribe2000.climbinggear.contract.inventory.DerivedStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface DashboardRoutes : NavKey

/**
 * What needs the user's attention. The first page of the app.
 *
 * @property status name of the [DerivedStatus] to show first, or null for everything. The user can change it there.
 */
@Serializable
@SerialName("dashboard")
data class DashboardRoute(
    val status: String? = null,
) : DashboardRoutes

/** @param actions further buttons at the top */
fun EntryProviderScope<NavKey>.dashboardPages(
    navigation: Navigator,
    actions: @Composable () -> Unit,
) {
    entry<DashboardRoute> { route ->
        val status = route.status
        ListWithItemDetails(navigation) { selected, open ->
            DashboardScreen(
                selected,
                initialStatus = DerivedStatus.entries.find { it.name == status },
                onOpenItem = open,
                onAddItem = { clubId -> navigation.open(ItemEditorRoute(clubId = clubId)) },
                actions = actions,
            )
        }
    }
}

package com.floribe2000.climbinggear.client.shell

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import com.floribe2000.climbinggear.client.dashboard.api.DashboardRoute
import com.floribe2000.climbinggear.client.inspections.api.SessionsRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemsRoute
import com.floribe2000.climbinggear.client.inventory.api.KitsRoute
import com.floribe2000.climbinggear.client.reminders.api.ReminderTarget
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.dashboard_title
import com.floribe2000.climbinggear.client.resources.ic_checklist
import com.floribe2000.climbinggear.client.resources.ic_dashboard
import com.floribe2000.climbinggear.client.resources.ic_items
import com.floribe2000.climbinggear.client.resources.ic_kit
import com.floribe2000.climbinggear.client.resources.inspections_sessions_title
import com.floribe2000.climbinggear.client.resources.inventory_items_title
import com.floribe2000.climbinggear.client.resources.inventory_kits_title
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** A page that can be reached from every other main page. */
internal class MainPage(
    private val route: Any,
    val label: StringResource,
    val icon: DrawableResource,
) {
    fun isShown(entry: NavBackStackEntry?): Boolean = entry?.destination?.hasRoute(route::class) == true

    /**
     * Always directly above the start page, so that going back never leads through all pages visited before. The page
     * looks the way the user left it, for example with the same filter. Only
     * going back closes it.
     */
    fun open(navigation: NavController) {
        if (route is DashboardRoute) {
            navigation.returnToDashboard()
        } else {
            navigation.navigate(route) {
                popUpTo<DashboardRoute> { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
}

/** Not navigate, because that would restore the page that was above the start page. */
private fun NavController.returnToDashboard() = popBackStack<DashboardRoute>(inclusive = false, saveState = true)

/**
 * Opens the page that a reminder leads to. If another page than a main page is open, it stays below, because it can be
 * an editor with changes that were not saved.
 */
internal fun NavController.open(target: ReminderTarget) {
    val current = currentBackStackEntry
    when (target) {
        is ReminderTarget.Item -> {
            val isOpen =
                current?.destination?.hasRoute<ItemRoute>() == true && current.toRoute<ItemRoute>().id == target.id
            if (!isOpen) navigate(ItemRoute(target.id))
        }

        is ReminderTarget.Dashboard -> {
            val replacesStartPage = mainPages.any { it.isShown(current) }
            if (replacesStartPage) returnToDashboard()
            // A new page, because the open one keeps the filter that the user has chosen there.
            navigate(DashboardRoute(target.status?.name)) {
                if (replacesStartPage) popUpTo<DashboardRoute> { inclusive = true }
            }
        }
    }
}

internal val mainPages =
    listOf(
        MainPage(DashboardRoute(), Res.string.dashboard_title, Res.drawable.ic_dashboard),
        MainPage(ItemsRoute, Res.string.inventory_items_title, Res.drawable.ic_items),
        MainPage(KitsRoute, Res.string.inventory_kits_title, Res.drawable.ic_kit),
        MainPage(SessionsRoute, Res.string.inspections_sessions_title, Res.drawable.ic_checklist),
    )

/** @param insets the space that the system needs below */
@Composable
internal fun MainNavigation(
    navigation: NavController,
    currentPage: NavBackStackEntry?,
    insets: WindowInsets,
) {
    NavigationBar(windowInsets = insets) {
        mainPages.forEach { page ->
            NavigationBarItem(
                selected = page.isShown(currentPage),
                onClick = { if (!page.isShown(currentPage)) page.open(navigation) },
                icon = { Icon(painterResource(page.icon), contentDescription = null) },
                label = { Text(stringResource(page.label)) },
            )
        }
    }
}

/** The same on wide windows, where the space at the side is easier to spare. */
@Composable
internal fun MainNavigationRail(
    navigation: NavController,
    currentPage: NavBackStackEntry?,
) {
    NavigationRail {
        mainPages.forEach { page ->
            NavigationRailItem(
                selected = page.isShown(currentPage),
                onClick = { if (!page.isShown(currentPage)) page.open(navigation) },
                icon = { Icon(painterResource(page.icon), contentDescription = null) },
                label = { Text(stringResource(page.label)) },
            )
        }
    }
}

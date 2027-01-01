package com.floribe2000.climbinggear.client.shell

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.core.navigation.Navigator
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
    private val route: NavKey,
    val label: StringResource,
    val icon: DrawableResource,
) {
    fun isShown(current: NavKey): Boolean = current::class == route::class

    fun open(navigation: Navigator) = navigation.showMainPage(route)
}

/**
 * Opens the page that a reminder leads to. If another page than a main page is open, it stays below, because it can be
 * an editor with changes that were not saved.
 */
internal fun Navigator.open(target: ReminderTarget) {
    when (target) {
        is ReminderTarget.Item -> {
            val route = ItemRoute(target.id)
            if (current != route) open(route)
        }

        is ReminderTarget.Dashboard -> {
            // A new page, because the open one keeps the filter that the user has chosen there.
            val route = DashboardRoute(target.status?.name)
            if (mainPages.any { it.isShown(current) }) {
                leaveMainPage()
                replace<DashboardRoute>(route)
            } else {
                open(route)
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
    navigation: Navigator,
    currentPage: NavKey,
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
    navigation: Navigator,
    currentPage: NavKey,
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

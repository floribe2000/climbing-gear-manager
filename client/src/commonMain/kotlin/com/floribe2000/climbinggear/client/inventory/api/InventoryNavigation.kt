package com.floribe2000.climbinggear.client.inventory.api

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.floribe2000.climbinggear.client.inventory.ItemDetailScreen
import com.floribe2000.climbinggear.client.inventory.ItemEditorScreen
import com.floribe2000.climbinggear.client.inventory.ItemListScreen
import com.floribe2000.climbinggear.client.inventory.KitDetailScreen
import com.floribe2000.climbinggear.client.inventory.KitEditorScreen
import com.floribe2000.climbinggear.client.inventory.KitListScreen
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** All items of the chosen inventory. */
@Serializable
@SerialName("items")
data object ItemsRoute

@Serializable
@SerialName("item")
data class ItemRoute(
    val id: String,
)

/**
 * @property id null to create a new item
 * @property copyOf id of the item whose general properties the new one gets
 * @property clubId the club that a new item belongs to, or null for the user. A copy belongs to the same owner as the
 * original.
 */
@Serializable
@SerialName("edit-item")
data class ItemEditorRoute(
    val id: String? = null,
    val copyOf: String? = null,
    val clubId: String? = null,
)

/** All kits of the chosen inventory. */
@Serializable
@SerialName("kits")
data object KitsRoute

@Serializable
@SerialName("kit")
data class KitRoute(
    val id: String,
)

/**
 * @property id null to create a new kit
 * @property clubId the club that a new kit belongs to, or null for the user
 */
@Serializable
@SerialName("edit-kit")
data class KitEditorRoute(
    val id: String? = null,
    val clubId: String? = null,
)

/** @param listActions further buttons at the top of the lists */
fun NavGraphBuilder.inventoryGraph(
    navigation: NavController,
    listActions: @Composable () -> Unit,
) {
    composable<ItemsRoute> {
        ItemListScreen(
            onOpenItem = { navigation.navigate(ItemRoute(it)) },
            onAddItem = { clubId -> navigation.navigate(ItemEditorRoute(clubId = clubId)) },
            actions = listActions,
        )
    }
    composable<ItemRoute> { entry ->
        val id = entry.toRoute<ItemRoute>().id
        ItemDetailScreen(
            itemId = id,
            onBack = { navigation.popBackStack<ItemRoute>(inclusive = true) },
            onEdit = { navigation.navigate(ItemEditorRoute(id)) },
            onCopy = { navigation.navigate(ItemEditorRoute(copyOf = id)) },
        )
    }
    composable<ItemEditorRoute> { entry ->
        val route = entry.toRoute<ItemEditorRoute>()
        ItemEditorScreen(
            route,
            onClose = { navigation.popBackStack<ItemEditorRoute>(inclusive = true) },
            onSaved = { ids ->
                navigation.popBackStack<ItemEditorRoute>(inclusive = true)
                if (route.copyOf != null) navigation.showCopies(ids)
            },
        )
    }
    kitGraph(navigation, listActions)
}

private fun NavGraphBuilder.kitGraph(
    navigation: NavController,
    listActions: @Composable () -> Unit,
) {
    composable<KitsRoute> {
        KitListScreen(
            onOpenKit = { navigation.navigate(KitRoute(it)) },
            onAddKit = { clubId -> navigation.navigate(KitEditorRoute(clubId = clubId)) },
            actions = listActions,
        )
    }
    composable<KitRoute> { entry ->
        val id = entry.toRoute<KitRoute>().id
        KitDetailScreen(
            kitId = id,
            onBack = { navigation.popBackStack<KitRoute>(inclusive = true) },
            onEdit = { navigation.navigate(KitEditorRoute(id)) },
            onOpenItem = { navigation.navigate(ItemRoute(it)) },
        )
    }
    composable<KitEditorRoute> { entry ->
        KitEditorScreen(
            route = entry.toRoute<KitEditorRoute>(),
            onClose = { navigation.popBackStack<KitEditorRoute>(inclusive = true) },
        )
    }
}

/** The new items instead of the original show that it worked. */
private fun NavController.showCopies(ids: List<String>) {
    popBackStack<ItemRoute>(inclusive = true)
    when {
        // It can be copied again right away.
        ids.size == 1 -> {
            navigate(ItemRoute(ids.single()))
        }

        !popBackStack<ItemsRoute>(inclusive = false) -> {
            // Otherwise the list comes back later with an old filter that may not show the copies.
            clearBackStack<ItemsRoute>()
            navigate(ItemsRoute) { popUpTo(graph.findStartDestination().id) }
        }
    }
}

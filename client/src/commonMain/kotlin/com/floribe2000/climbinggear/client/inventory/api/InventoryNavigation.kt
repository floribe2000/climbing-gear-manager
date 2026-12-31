package com.floribe2000.climbinggear.client.inventory.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.ui.ListWithDetails
import com.floribe2000.climbinggear.client.inspections.api.CheckRoute
import com.floribe2000.climbinggear.client.inspections.api.InspectionRoute
import com.floribe2000.climbinggear.client.inventory.ItemDetailScreen
import com.floribe2000.climbinggear.client.inventory.ItemEditorScreen
import com.floribe2000.climbinggear.client.inventory.ItemListScreen
import com.floribe2000.climbinggear.client.inventory.KitDetailScreen
import com.floribe2000.climbinggear.client.inventory.KitEditorScreen
import com.floribe2000.climbinggear.client.inventory.KitListScreen
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inventory_choose
import com.floribe2000.climbinggear.client.resources.inventory_kit_choose
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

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
        ListWithItemDetails(navigation) { selected, open ->
            ItemListScreen(
                selected,
                onOpenItem = open,
                onAddItem = { clubId -> navigation.navigate(ItemEditorRoute(clubId = clubId)) },
                actions = listActions,
            )
        }
    }
    composable<ItemRoute> { entry ->
        val close: () -> Unit = { navigation.popBackStack<ItemRoute>(inclusive = true) }
        ItemDetails(entry.toRoute<ItemRoute>().id, navigation, onBack = close, onDeleted = close)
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
        ListWithDetails(
            listId = chosenInventory(),
            onOpen = { navigation.navigate(KitRoute(it)) },
            hint = stringResource(Res.string.inventory_kit_choose),
            details = { id, close -> KitDetails(id, navigation, onBack = null, onDeleted = close) },
        ) { selected, open ->
            KitListScreen(
                selected,
                onOpenKit = open,
                onAddKit = { clubId -> navigation.navigate(KitEditorRoute(clubId = clubId)) },
                actions = listActions,
            )
        }
    }
    composable<KitRoute> { entry ->
        val close: () -> Unit = { navigation.popBackStack<KitRoute>(inclusive = true) }
        KitDetails(entry.toRoute<KitRoute>().id, navigation, onBack = close, onDeleted = close)
    }
    composable<KitEditorRoute> { entry ->
        KitEditorScreen(
            route = entry.toRoute<KitEditorRoute>(),
            onClose = { navigation.popBackStack<KitEditorRoute>(inclusive = true) },
        )
    }
}

/** A main page with a [list] of items. On wide windows the details of a touched item are next to it. */
@Composable
fun ListWithItemDetails(
    navigation: NavController,
    list: @Composable (selected: String?, open: (id: String) -> Unit) -> Unit,
) = ListWithDetails(
    listId = chosenInventory(),
    onOpen = { navigation.navigate(ItemRoute(it)) },
    hint = stringResource(Res.string.inventory_choose),
    details = { id, close -> ItemDetails(id, navigation, onBack = null, onDeleted = close) },
    list = list,
)

@Composable
private fun chosenInventory(): String {
    val chosen by koinInject<Inventories>().chosen.collectAsStateWithLifecycle()
    return chosen.id
}

@Composable
private fun ItemDetails(
    id: String,
    navigation: NavController,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
) = ItemDetailScreen(
    itemId = id,
    onBack = onBack,
    onDeleted = onDeleted,
    onEdit = { navigation.navigate(ItemEditorRoute(id)) },
    onCopy = { navigation.navigate(ItemEditorRoute(copyOf = id)) },
    onCheck = { navigation.navigate(CheckRoute(id)) },
    onOpenInspection = { navigation.navigate(InspectionRoute(it)) },
)

@Composable
private fun KitDetails(
    id: String,
    navigation: NavController,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
) = KitDetailScreen(
    kitId = id,
    onBack = onBack,
    onDeleted = onDeleted,
    onEdit = { navigation.navigate(KitEditorRoute(id)) },
    onOpenItem = { navigation.navigate(ItemRoute(it)) },
)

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

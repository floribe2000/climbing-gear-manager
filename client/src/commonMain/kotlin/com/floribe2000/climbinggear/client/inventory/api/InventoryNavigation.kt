package com.floribe2000.climbinggear.client.inventory.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.navigation.Navigator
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

@Serializable
sealed interface InventoryRoutes : NavKey

/** All items of the chosen inventory. */
@Serializable
@SerialName("items")
data object ItemsRoute : InventoryRoutes

@Serializable
@SerialName("item")
data class ItemRoute(
    val id: String,
) : InventoryRoutes

/**
 * @property id null to create a new item
 * @property copyOf id of the item whose general properties the new one gets
 * @property partId the part of [copyOf] that becomes an item of its own, or null for a copy of the whole item
 * @property clubId the club that a new item belongs to, or null for the user. A copy belongs to the same owner as the
 * original.
 */
@Serializable
@SerialName("edit-item")
data class ItemEditorRoute(
    val id: String? = null,
    val copyOf: String? = null,
    val partId: String? = null,
    val clubId: String? = null,
) : InventoryRoutes

/** All kits of the chosen inventory. */
@Serializable
@SerialName("kits")
data object KitsRoute : InventoryRoutes

@Serializable
@SerialName("kit")
data class KitRoute(
    val id: String,
) : InventoryRoutes

/**
 * @property id null to create a new kit
 * @property clubId the club that a new kit belongs to, or null for the user
 */
@Serializable
@SerialName("edit-kit")
data class KitEditorRoute(
    val id: String? = null,
    val clubId: String? = null,
) : InventoryRoutes

/** @param listActions further buttons at the top of the lists */
fun EntryProviderScope<NavKey>.inventoryPages(
    navigation: Navigator,
    listActions: @Composable () -> Unit,
) {
    entry<ItemsRoute> {
        ListWithItemDetails(navigation) { selected, open ->
            ItemListScreen(
                selected,
                onOpenItem = open,
                onAddItem = { clubId -> navigation.open(ItemEditorRoute(clubId = clubId)) },
                actions = listActions,
            )
        }
    }
    entry<ItemRoute> { route ->
        val close: () -> Unit = { navigation.close<ItemRoute>() }
        ItemDetails(route.id, navigation, onBack = close, onDeleted = close)
    }
    entry<ItemEditorRoute> { route ->
        ItemEditorScreen(
            route,
            onClose = { navigation.close<ItemEditorRoute>() },
            onSaved = { ids ->
                navigation.close<ItemEditorRoute>()
                if (route.copyOf != null) navigation.showCopies(ids)
            },
        )
    }
    kitPages(navigation, listActions)
}

private fun EntryProviderScope<NavKey>.kitPages(
    navigation: Navigator,
    listActions: @Composable () -> Unit,
) {
    entry<KitsRoute> {
        ListWithDetails(
            listId = chosenInventory(),
            onOpen = { navigation.open(KitRoute(it)) },
            hint = stringResource(Res.string.inventory_kit_choose),
            details = { id, close -> KitDetails(id, navigation, onBack = null, onDeleted = close) },
        ) { selected, open ->
            KitListScreen(
                selected,
                onOpenKit = open,
                onAddKit = { clubId -> navigation.open(KitEditorRoute(clubId = clubId)) },
                actions = listActions,
            )
        }
    }
    entry<KitRoute> { route ->
        val close: () -> Unit = { navigation.close<KitRoute>() }
        KitDetails(route.id, navigation, onBack = close, onDeleted = close)
    }
    entry<KitEditorRoute> { route ->
        KitEditorScreen(
            route = route,
            onClose = { navigation.close<KitEditorRoute>() },
        )
    }
}

/** A main page with a [list] of items. On wide windows the details of a touched item are next to it. */
@Composable
fun ListWithItemDetails(
    navigation: Navigator,
    list: @Composable (selected: String?, open: (id: String) -> Unit) -> Unit,
) = ListWithDetails(
    listId = chosenInventory(),
    onOpen = { navigation.open(ItemRoute(it)) },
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
    navigation: Navigator,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
) = ItemDetailScreen(
    itemId = id,
    onBack = onBack,
    onDeleted = onDeleted,
    onEdit = { navigation.open(ItemEditorRoute(id)) },
    onCopy = { navigation.open(ItemEditorRoute(copyOf = id)) },
    onSeparatePart = { navigation.open(ItemEditorRoute(copyOf = id, partId = it)) },
    onCheck = { navigation.open(CheckRoute(id)) },
    onOpenInspection = { navigation.open(InspectionRoute(it)) },
)

@Composable
private fun KitDetails(
    id: String,
    navigation: Navigator,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
) = KitDetailScreen(
    kitId = id,
    onBack = onBack,
    onDeleted = onDeleted,
    onEdit = { navigation.open(KitEditorRoute(id)) },
    onOpenItem = { navigation.open(ItemRoute(it)) },
)

/** The new items instead of the original show that it worked. */
private fun Navigator.showCopies(ids: List<String>) {
    close<ItemRoute>()
    when {
        // It can be copied again right away.
        ids.size == 1 -> open(ItemRoute(ids.single()))

        // Otherwise the list comes back later with an old filter that may not show the copies.
        !returnTo<ItemsRoute>() -> showMainPage(ItemsRoute, asLeft = false)
    }
}

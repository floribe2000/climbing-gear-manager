package com.floribe2000.climbinggear.client.inventory.api

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.floribe2000.climbinggear.client.inventory.ItemDetailScreen
import com.floribe2000.climbinggear.client.inventory.ItemEditorScreen
import com.floribe2000.climbinggear.client.inventory.ItemListScreen
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** All items of the user. */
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
 */
@Serializable
@SerialName("edit-item")
data class ItemEditorRoute(
    val id: String? = null,
    val copyOf: String? = null,
)

/** @param listActions further buttons at the top of the start screen */
fun NavGraphBuilder.inventoryGraph(
    navigation: NavController,
    listActions: @Composable () -> Unit,
) {
    composable<ItemsRoute> {
        ItemListScreen(
            onOpenItem = { navigation.navigate(ItemRoute(it)) },
            onAddItem = { navigation.navigate(ItemEditorRoute()) },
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
                when {
                    route.copyOf == null -> navigation.popBackStack<ItemEditorRoute>(inclusive = true)

                    // The new item instead of the original shows that it worked, and it can be copied again.
                    ids.size == 1 -> navigation.navigate(ItemRoute(ids.single())) { popUpTo<ItemsRoute>() }

                    else -> navigation.popBackStack<ItemsRoute>(inclusive = false)
                }
            },
        )
    }
}

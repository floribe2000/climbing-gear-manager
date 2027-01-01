package com.floribe2000.climbinggear.client.gearconfig.api

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.floribe2000.climbinggear.client.gearconfig.MaterialEditorScreen
import com.floribe2000.climbinggear.client.gearconfig.MaterialListScreen
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Where an admin maintains the materials. */
@Serializable
@SerialName("materials")
data object MaterialsRoute

/** @property id null to create a new material */
@Serializable
@SerialName("edit-material")
data class MaterialEditorRoute(
    val id: String? = null,
)

/** Pages for admins. The server refuses changes of everybody else. */
fun NavGraphBuilder.gearConfigGraph(navigation: NavController) {
    composable<MaterialsRoute> {
        MaterialListScreen(
            onBack = { navigation.popBackStack<MaterialsRoute>(inclusive = true) },
            onAdd = { navigation.navigate(MaterialEditorRoute()) },
            onEdit = { navigation.navigate(MaterialEditorRoute(it)) },
        )
    }
    composable<MaterialEditorRoute> { entry ->
        MaterialEditorScreen(
            materialId = entry.toRoute<MaterialEditorRoute>().id,
            onClose = { navigation.popBackStack<MaterialEditorRoute>(inclusive = true) },
        )
    }
}

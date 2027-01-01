package com.floribe2000.climbinggear.client.gearconfig.api

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.floribe2000.climbinggear.client.gearconfig.MaterialEditorScreen
import com.floribe2000.climbinggear.client.gearconfig.MaterialListScreen
import com.floribe2000.climbinggear.client.gearconfig.QuestionCategoriesScreen
import com.floribe2000.climbinggear.client.gearconfig.QuestionEditorScreen
import com.floribe2000.climbinggear.client.gearconfig.QuestionListScreen
import com.floribe2000.climbinggear.contract.inventory.Category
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

/** Where an admin chooses the category whose questions to maintain. */
@Serializable
@SerialName("questions")
data object QuestionCategoriesRoute

@Serializable
@SerialName("category-questions")
data class QuestionsRoute(
    val category: String,
)

/**
 * @property category the one that a new question belongs to
 * @property id null to create a new question
 */
@Serializable
@SerialName("edit-question")
data class QuestionEditorRoute(
    val category: String,
    val id: String? = null,
) {
    /** Somebody can write anything into the address of a page. */
    internal val checkedCategory get() = categoryOf(category)
}

private fun categoryOf(name: String) = Category.selectable.find { it.name == name } ?: Category.OTHER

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
    questionGraph(navigation)
}

private fun NavGraphBuilder.questionGraph(navigation: NavController) {
    composable<QuestionCategoriesRoute> {
        QuestionCategoriesScreen(
            onBack = { navigation.popBackStack<QuestionCategoriesRoute>(inclusive = true) },
            onOpen = { navigation.navigate(QuestionsRoute(it.name)) },
        )
    }
    composable<QuestionsRoute> { entry ->
        val category = entry.toRoute<QuestionsRoute>().category
        QuestionListScreen(
            category = categoryOf(category),
            onBack = { navigation.popBackStack<QuestionsRoute>(inclusive = true) },
            onAdd = { navigation.navigate(QuestionEditorRoute(category)) },
            onEdit = { navigation.navigate(QuestionEditorRoute(category, it)) },
        )
    }
    composable<QuestionEditorRoute> { entry ->
        QuestionEditorScreen(
            route = entry.toRoute<QuestionEditorRoute>(),
            onClose = { navigation.popBackStack<QuestionEditorRoute>(inclusive = true) },
        )
    }
}

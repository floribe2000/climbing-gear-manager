package com.floribe2000.climbinggear.client.gearconfig.api

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import com.floribe2000.climbinggear.client.gearconfig.MaterialEditorScreen
import com.floribe2000.climbinggear.client.gearconfig.MaterialListScreen
import com.floribe2000.climbinggear.client.gearconfig.QuestionCategoriesScreen
import com.floribe2000.climbinggear.client.gearconfig.QuestionEditorScreen
import com.floribe2000.climbinggear.client.gearconfig.QuestionListScreen
import com.floribe2000.climbinggear.contract.inventory.Category
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface GearConfigRoutes : NavKey

/** Where an admin maintains the materials. */
@Serializable
@SerialName("materials")
data object MaterialsRoute : GearConfigRoutes

/** @property id null to create a new material */
@Serializable
@SerialName("edit-material")
data class MaterialEditorRoute(
    val id: String? = null,
) : GearConfigRoutes

/** Where an admin chooses the category whose questions to maintain. */
@Serializable
@SerialName("questions")
data object QuestionCategoriesRoute : GearConfigRoutes

@Serializable
@SerialName("category-questions")
data class QuestionsRoute(
    val category: String,
) : GearConfigRoutes

/**
 * @property category the one that a new question belongs to
 * @property id null to create a new question
 */
@Serializable
@SerialName("edit-question")
data class QuestionEditorRoute(
    val category: String,
    val id: String? = null,
) : GearConfigRoutes {
    /** Somebody can write anything into the address of a page. */
    internal val checkedCategory get() = categoryOf(category)
}

private fun categoryOf(name: String) = Category.selectable.find { it.name == name } ?: Category.OTHER

/** Pages for admins. The server refuses changes of everybody else. */
fun EntryProviderScope<NavKey>.gearConfigPages(navigation: Navigator) {
    entry<MaterialsRoute> {
        MaterialListScreen(
            onBack = { navigation.close<MaterialsRoute>() },
            onAdd = { navigation.open(MaterialEditorRoute()) },
            onEdit = { navigation.open(MaterialEditorRoute(it)) },
        )
    }
    entry<MaterialEditorRoute> { route ->
        MaterialEditorScreen(
            materialId = route.id,
            onClose = { navigation.close<MaterialEditorRoute>() },
        )
    }
    questionPages(navigation)
}

private fun EntryProviderScope<NavKey>.questionPages(navigation: Navigator) {
    entry<QuestionCategoriesRoute> {
        QuestionCategoriesScreen(
            onBack = { navigation.close<QuestionCategoriesRoute>() },
            onOpen = { navigation.open(QuestionsRoute(it.name)) },
        )
    }
    entry<QuestionsRoute> { route ->
        val category = route.category
        QuestionListScreen(
            category = categoryOf(category),
            onBack = { navigation.close<QuestionsRoute>() },
            onAdd = { navigation.open(QuestionEditorRoute(category)) },
            onEdit = { navigation.open(QuestionEditorRoute(category, it)) },
        )
    }
    entry<QuestionEditorRoute> { route ->
        QuestionEditorScreen(
            route = route,
            onClose = { navigation.close<QuestionEditorRoute>() },
        )
    }
}

package com.floribe2000.climbinggear.client.account.api

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.account.AccountScreen
import com.floribe2000.climbinggear.client.clubs.api.ClubAdminRoute
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialsRoute
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionCategoriesRoute
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface AccountRoutes : NavKey

@Serializable
@SerialName("account")
data object AccountRoute : AccountRoutes

fun EntryProviderScope<NavKey>.accountGraph(
    navigation: Navigator,
    appVersion: String,
) {
    entry<AccountRoute> {
        AccountScreen(
            appVersion,
            onBack = { navigation.close<AccountRoute>() },
            onManageClubs = { navigation.open(ClubAdminRoute) },
            onManageMaterials = { navigation.open(MaterialsRoute) },
            onManageQuestions = { navigation.open(QuestionCategoriesRoute) },
        )
    }
}

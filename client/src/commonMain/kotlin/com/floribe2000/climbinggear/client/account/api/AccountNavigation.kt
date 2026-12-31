package com.floribe2000.climbinggear.client.account.api

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.floribe2000.climbinggear.client.account.AccountScreen
import com.floribe2000.climbinggear.client.clubs.api.ClubAdminRoute
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialsRoute
import com.floribe2000.climbinggear.client.gearconfig.api.QuestionCategoriesRoute
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("account")
data object AccountRoute

fun NavGraphBuilder.accountGraph(
    navigation: NavController,
    appVersion: String,
) {
    composable<AccountRoute> {
        AccountScreen(
            appVersion,
            onBack = { navigation.popBackStack<AccountRoute>(inclusive = true) },
            onManageClubs = { navigation.navigate(ClubAdminRoute) },
            onManageMaterials = { navigation.navigate(MaterialsRoute) },
            onManageQuestions = { navigation.navigate(QuestionCategoriesRoute) },
        )
    }
}

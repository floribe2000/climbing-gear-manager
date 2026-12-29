package com.floribe2000.climbinggear.client.account.api

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.floribe2000.climbinggear.client.account.AccountScreen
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
        AccountScreen(appVersion, onBack = { navigation.popBackStack<AccountRoute>(inclusive = true) })
    }
}

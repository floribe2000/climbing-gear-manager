package com.floribe2000.climbinggear.client.clubs.api

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.floribe2000.climbinggear.client.clubs.ClubAdminScreen
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Where an admin creates clubs and chooses their members. */
@Serializable
@SerialName("clubs")
data object ClubAdminRoute

fun NavGraphBuilder.clubGraph(navigation: NavController) {
    composable<ClubAdminRoute> {
        ClubAdminScreen(onBack = { navigation.popBackStack<ClubAdminRoute>(inclusive = true) })
    }
}

package com.floribe2000.climbinggear.client.clubs.api

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.clubs.ClubAdminScreen
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface ClubRoutes : NavKey

/** Where an admin creates clubs and chooses their members. */
@Serializable
@SerialName("clubs")
data object ClubAdminRoute : ClubRoutes

fun EntryProviderScope<NavKey>.clubPages(navigation: Navigator) {
    entry<ClubAdminRoute> {
        ClubAdminScreen(onBack = { navigation.close<ClubAdminRoute>() })
    }
}

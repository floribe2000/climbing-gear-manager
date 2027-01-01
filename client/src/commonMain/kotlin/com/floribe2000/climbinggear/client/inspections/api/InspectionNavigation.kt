package com.floribe2000.climbinggear.client.inspections.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.ui.ListWithDetails
import com.floribe2000.climbinggear.client.inspections.CheckScreen
import com.floribe2000.climbinggear.client.inspections.InspectionDetailScreen
import com.floribe2000.climbinggear.client.inspections.SessionDetailScreen
import com.floribe2000.climbinggear.client.inspections.SessionListScreen
import com.floribe2000.climbinggear.client.inspections.StartSessionScreen
import com.floribe2000.climbinggear.client.inventory.api.ItemRoute
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.inspections_session_choose
import com.floribe2000.climbinggear.client.core.navigation.Navigator
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Serializable
sealed interface InspectionRoutes : NavKey

/** The sessions of the chosen inventory. */
@Serializable
@SerialName("checks")
data object SessionsRoute : InspectionRoutes

@Serializable
@SerialName("session")
data class SessionRoute(
    val id: String,
) : InspectionRoutes

/** @property clubId the club whose gear is checked, or null for the user's own gear */
@Serializable
@SerialName("start-session")
data class StartSessionRoute(
    val clubId: String? = null,
) : InspectionRoutes

/** @property sessionId null to check the item on its own */
@Serializable
@SerialName("check")
data class CheckRoute(
    val itemId: String,
    val sessionId: String? = null,
) : InspectionRoutes

/** A check from the past. */
@Serializable
@SerialName("inspection")
data class InspectionRoute(
    val id: String,
) : InspectionRoutes

/** @param listActions further buttons at the top of the list */
fun EntryProviderScope<NavKey>.inspectionGraph(
    navigation: Navigator,
    listActions: @Composable () -> Unit,
) {
    entry<SessionsRoute> {
        val inventory by koinInject<Inventories>().chosen.collectAsStateWithLifecycle()
        ListWithDetails(
            listId = inventory.id,
            onOpen = { navigation.open(SessionRoute(it)) },
            hint = stringResource(Res.string.inspections_session_choose),
            details = { id, close -> SessionDetails(id, navigation, onBack = null, onDeleted = close) },
        ) { selected, open ->
            SessionListScreen(
                selected,
                onOpenSession = open,
                onStart = { clubId -> navigation.open(StartSessionRoute(clubId)) },
                actions = listActions,
            )
        }
    }
    entry<SessionRoute> { route ->
        val close: () -> Unit = { navigation.close<SessionRoute>() }
        SessionDetails(route.id, navigation, onBack = close, onDeleted = close)
    }
    entry<StartSessionRoute> { route ->
        StartSessionScreen(
            route,
            onClose = { navigation.close<StartSessionRoute>() },
            onStarted = { id ->
                navigation.replace<StartSessionRoute>(SessionRoute(id))
            },
        )
    }
    entry<CheckRoute> { route ->
        CheckScreen(
            route,
            onClose = { navigation.close<CheckRoute>() },
            // Instead of the current item, so that going back leads to the session.
            onNext = { id ->
                navigation.replace<CheckRoute>(route.copy(itemId = id))
            },
        )
    }
    entry<InspectionRoute> { route ->
        InspectionDetailScreen(
            route.id,
            onClose = { navigation.close<InspectionRoute>() },
            onOpenItem = { navigation.open(ItemRoute(it)) },
        )
    }
}

@Composable
private fun SessionDetails(
    id: String,
    navigation: Navigator,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
) = SessionDetailScreen(
    sessionId = id,
    onBack = onBack,
    onDeleted = onDeleted,
    onCheck = { itemId -> navigation.open(CheckRoute(itemId, sessionId = id)) },
    onOpenItem = { itemId -> navigation.open(ItemRoute(itemId)) },
    onOpenInspection = { navigation.open(InspectionRoute(it)) },
)

package com.floribe2000.climbinggear.client.inspections.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The sessions of the chosen inventory. */
@Serializable
@SerialName("checks")
data object SessionsRoute

@Serializable
@SerialName("session")
data class SessionRoute(
    val id: String,
)

/** @property clubId the club whose gear is checked, or null for the user's own gear */
@Serializable
@SerialName("start-session")
data class StartSessionRoute(
    val clubId: String? = null,
)

/** @property sessionId null to check the item on its own */
@Serializable
@SerialName("check")
data class CheckRoute(
    val itemId: String,
    val sessionId: String? = null,
)

/** A check from the past. */
@Serializable
@SerialName("inspection")
data class InspectionRoute(
    val id: String,
)

/** @param listActions further buttons at the top of the list */
fun NavGraphBuilder.inspectionGraph(
    navigation: NavController,
    listActions: @Composable () -> Unit,
) {
    composable<SessionsRoute> {
        val inventory by koinInject<Inventories>().chosen.collectAsStateWithLifecycle()
        ListWithDetails(
            listId = inventory.id,
            onOpen = { navigation.navigate(SessionRoute(it)) },
            hint = stringResource(Res.string.inspections_session_choose),
            details = { id, close -> SessionDetails(id, navigation, onBack = null, onDeleted = close) },
        ) { selected, open ->
            SessionListScreen(
                selected,
                onOpenSession = open,
                onStart = { clubId -> navigation.navigate(StartSessionRoute(clubId)) },
                actions = listActions,
            )
        }
    }
    composable<SessionRoute> { entry ->
        val close: () -> Unit = { navigation.popBackStack<SessionRoute>(inclusive = true) }
        SessionDetails(entry.toRoute<SessionRoute>().id, navigation, onBack = close, onDeleted = close)
    }
    composable<StartSessionRoute> { entry ->
        StartSessionScreen(
            entry.toRoute<StartSessionRoute>(),
            onClose = { navigation.popBackStack<StartSessionRoute>(inclusive = true) },
            onStarted = { id ->
                navigation.navigate(SessionRoute(id)) { popUpTo<StartSessionRoute> { inclusive = true } }
            },
        )
    }
    composable<CheckRoute> { entry ->
        val route = entry.toRoute<CheckRoute>()
        CheckScreen(
            route,
            onClose = { navigation.popBackStack<CheckRoute>(inclusive = true) },
            // Instead of the current item, so that going back leads to the session.
            onNext = { id ->
                navigation.navigate(route.copy(itemId = id)) { popUpTo<CheckRoute> { inclusive = true } }
            },
        )
    }
    composable<InspectionRoute> { entry ->
        InspectionDetailScreen(
            entry.toRoute<InspectionRoute>().id,
            onClose = { navigation.popBackStack<InspectionRoute>(inclusive = true) },
            onOpenItem = { navigation.navigate(ItemRoute(it)) },
        )
    }
}

@Composable
private fun SessionDetails(
    id: String,
    navigation: NavController,
    onBack: (() -> Unit)?,
    onDeleted: () -> Unit,
) = SessionDetailScreen(
    sessionId = id,
    onBack = onBack,
    onDeleted = onDeleted,
    onCheck = { itemId -> navigation.navigate(CheckRoute(itemId, sessionId = id)) },
    onOpenItem = { itemId -> navigation.navigate(ItemRoute(itemId)) },
    onOpenInspection = { navigation.navigate(InspectionRoute(it)) },
)

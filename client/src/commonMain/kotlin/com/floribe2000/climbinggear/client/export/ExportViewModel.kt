package com.floribe2000.climbinggear.client.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.floribe2000.climbinggear.client.clubs.api.ClubInventory
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.client.inspections.api.Inspections
import com.floribe2000.climbinggear.client.inspections.api.Sessions
import com.floribe2000.climbinggear.client.inventory.api.Inventory
import com.floribe2000.climbinggear.client.inventory.api.Kits
import com.floribe2000.climbinggear.contract.export.GearExport
import com.floribe2000.climbinggear.core.GearJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.time.Clock

internal enum class ExportState { READY, RUNNING, FAILED }

internal class ExportViewModel(
    private val inventory: Inventory,
    private val kits: Kits,
    private val inspections: Inspections,
    private val sessions: Sessions,
    private val materials: MaterialQueries,
    private val files: FileSharing,
    private val today: Today,
    private val inventories: Inventories,
    engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    private val currentState = MutableStateFlow(ExportState.READY)
    val state: StateFlow<ExportState> = currentState.asStateFlow()

    /** The club whose gear is exported, or null for the user's own gear. */
    val club: StateFlow<ClubInventory?> =
        combine(inventories.chosen, inventories.clubs) { chosen, clubs -> clubs.find { it.id == chosen.clubId } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Before the first synchronisation has finished, the file would lack a part of the gear without saying so. */
    val isComplete: StateFlow<Boolean> =
        engine.state.map { it.hasSynced }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun export() {
        if (currentState.value == ExportState.RUNNING) return
        currentState.value = ExportState.RUNNING
        viewModelScope.launch {
            currentState.value =
                try {
                    files.share(file())
                    ExportState.READY
                } catch (e: CancellationException) {
                    throw e
                } catch (
                    // What a browser throws is not always an Exception.
                    @Suppress("TooGenericExceptionCaught") e: Throwable,
                ) {
                    // Without the message, which can contain what the user has written.
                    log.w { "The export failed: ${e::class.simpleName}" }
                    ExportState.FAILED
                }
        }
    }

    private suspend fun file(): SharedFile {
        val owner = inventories.chosen.value
        // First the items. If a synchronisation brings another one now, its material and inspections are not missed.
        val items = inventory.items().first()
        val export =
            GearExport.of(
                exportedAt = Clock.System.now(),
                materials = materials.materials().first(),
                items = items,
                kits = kits.kits().first(),
                inspections = inspections.inspections().first(),
                sessions = sessions.sessions().first().filter { it.owner == owner },
            )
        return SharedFile(
            name = "climbing-gear-${today.value}.json",
            mimeType = "application/json",
            content = withContext(Dispatchers.Default) { readableJson.encodeToString(export) },
        )
    }

    private companion object {
        val log = Logger.withTag("export")
        val readableJson = Json(GearJson) { prettyPrint = true }
    }
}

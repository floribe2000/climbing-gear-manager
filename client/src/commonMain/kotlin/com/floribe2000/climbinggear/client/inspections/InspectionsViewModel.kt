package com.floribe2000.climbinggear.client.inspections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.inventory.api.Inventory
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inventory.GearItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** Records and shows the inspections of one item. */
class InspectionsViewModel(
    private val itemId: String,
    private val repository: InspectionRepository,
    engine: SyncEngine,
    today: Today,
    scope: CoroutineScope,
) : ViewModel(scope) {
    /** Null while loading. */
    val inspections: StateFlow<List<Inspection>?> =
        repository.inspectionsOf(itemId).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val canEdit: StateFlow<Boolean> = engine.canEdit

    val today: StateFlow<LocalDate> = today.updates().stateIn(viewModelScope, SharingStarted.Eagerly, today.value)

    fun markChecked(
        date: LocalDate,
        notes: String,
    ) {
        viewModelScope.launch { repository.markChecked(itemId, date, notes) }
    }
}

/**
 * @property isLoading as long as this is true, a missing inspection does not mean that it does not exist
 * @property item null if it has been deleted
 * @property sessionTitle null if the inspection was made on its own, or its session has been deleted
 */
internal data class InspectionDetailState(
    val isLoading: Boolean = true,
    val inspection: Inspection? = null,
    val item: GearItem? = null,
    val sessionTitle: String? = null,
    val canEdit: Boolean = false,
)

internal class InspectionDetailViewModel(
    private val inspectionId: String,
    private val repository: InspectionRepository,
    sessions: SessionRepository,
    inventory: Inventory,
    engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<InspectionDetailState> =
        combine(
            repository.inspections(),
            sessions.sessions(),
            inventory.allItems(),
            engine.canEdit,
            engine.state,
        ) { inspections, allSessions, items, canEdit, sync ->
            val inspection = inspections.find { it.id == inspectionId }
            InspectionDetailState(
                isLoading = inspection == null && sync.isFirstSync,
                inspection = inspection,
                item = inspection?.let { items.find { item -> item.id == it.itemId } },
                sessionTitle = inspection?.sessionId?.let { id -> allSessions.find { it.id == id }?.title },
                canEdit = canEdit,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, InspectionDetailState())

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.delete(inspectionId)
            onDeleted()
        }
    }
}

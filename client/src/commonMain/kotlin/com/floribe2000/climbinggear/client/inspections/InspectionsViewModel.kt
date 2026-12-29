package com.floribe2000.climbinggear.client.inspections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.contract.inspections.Inspection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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

    fun delete(inspection: Inspection) {
        viewModelScope.launch { repository.delete(inspection.id) }
    }
}

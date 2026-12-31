package com.floribe2000.climbinggear.client.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * @property dueSoonWindowDays null until the server has sent the settings
 * @property canEdit see [SyncEngine.canEdit]
 */
data class SettingsState(
    val dueSoonWindowDays: Int? = null,
    val canEdit: Boolean = false,
)

class SettingsViewModel(
    private val repository: UserSettingsRepository,
    engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<SettingsState> =
        combine(repository.settings, engine.canEdit) { settings, canEdit ->
            SettingsState(settings?.dueSoonWindowDays, canEdit)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsState())

    /** Does nothing if the user cannot edit any more, which can happen while the choices are on the screen. */
    fun changeDueSoonWindow(days: Int) {
        if (!state.value.canEdit) return
        viewModelScope.launch { repository.update { it.copy(dueSoonWindowDays = days) } }
    }
}

package com.floribe2000.climbinggear.client.gearconfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.Loading
import com.floribe2000.climbinggear.client.resources.Res
import com.floribe2000.climbinggear.client.resources.gearconfig_archived_title
import com.floribe2000.climbinggear.client.resources.gearconfig_move_down
import com.floribe2000.climbinggear.client.resources.gearconfig_move_up
import com.floribe2000.climbinggear.client.resources.gearconfig_save_failed
import com.floribe2000.climbinggear.client.resources.ic_down
import com.floribe2000.climbinggear.client.resources.ic_up
import com.floribe2000.climbinggear.contract.gearconfig.ConfigRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * @property active in the order in which they are offered. Null while loading.
 * @property hasFailed the last change of the order was not saved
 */
internal data class ConfigListState<T>(
    val active: List<T>? = null,
    val archived: List<T> = emptyList(),
    val isSaving: Boolean = false,
    val hasFailed: Boolean = false,
)

/**
 * A list that admins maintain.
 *
 * @param save stores the records on the server. Throws [ApiException] if that fails.
 * @param withSortOrder returns the record at another position
 */
internal abstract class ConfigListViewModel<T : ConfigRecord>(
    records: Flow<List<T>>,
    private val engine: SyncEngine,
    scope: CoroutineScope,
    private val save: suspend (List<T>) -> Unit,
    private val withSortOrder: (record: T, sortOrder: Int) -> T,
) : ViewModel(scope) {
    private data class Saving(
        val isRunning: Boolean = false,
        val hasFailed: Boolean = false,
    )

    private val saving = MutableStateFlow(Saving())

    val state: StateFlow<ConfigListState<T>> =
        combine(records, engine.state, saving) { all, sync, saving ->
            val (archived, active) = all.partition { it.archived }
            ConfigListState(
                active.takeUnless { all.isEmpty() && sync.isFirstSync },
                archived,
                saving.isRunning,
                saving.hasFailed,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ConfigListState())

    init {
        // Otherwise this admin could change something that another one has changed long ago.
        engine.requestSync()
    }

    /** @param distance -1 for one place up, 1 for one place down */
    fun move(
        record: T,
        distance: Int,
    ) {
        val active = state.value.active.orEmpty()
        val changed = active.moved(active.indexOf(record), distance, withSortOrder)
        if (changed.isEmpty() || saving.value.isRunning) return
        saving.value = Saving(isRunning = true)
        viewModelScope.launch {
            saving.value =
                try {
                    save(changed)
                    Saving()
                } catch (_: ApiException) {
                    // Another admin may have changed one of the records. Then the next attempt starts from there.
                    engine.requestSync()
                    Saving(hasFailed = true)
                }
        }
    }
}

private const val ORDER_STEP = 10

/** Where something new belongs: after everything else. */
internal fun List<ConfigRecord>.nextSortOrder(): Int = (maxOfOrNull { it.sortOrder } ?: 0) + ORDER_STEP

/**
 * Moves the entry at [index] by [distance] places.
 *
 * @return the entries whose position has changed
 */
internal fun <T : ConfigRecord> List<T>.moved(
    index: Int,
    distance: Int,
    withSortOrder: (T, Int) -> T,
): List<T> {
    val target = index + distance
    if (index !in indices || target !in indices) return emptyList()
    val reordered = toMutableList().apply { add(target, removeAt(index)) }
    return reordered.mapIndexedNotNull { position, entry ->
        val order = (position + 1) * ORDER_STEP
        if (entry.sortOrder == order) null else withSortOrder(entry, order)
    }
}

/**
 * The content of a page with such a list.
 *
 * @param hint what applies to the whole list
 * @param name what a screen reader calls a record
 * @param onMove called with -1 for up and 1 for down
 * @param row gets the buttons for moving, or null for archived records
 */
@Composable
internal fun <T : ConfigRecord> ConfigList(
    state: ConfigListState<T>,
    hint: String,
    name: @Composable (record: T) -> String,
    onMove: (record: T, distance: Int) -> Unit,
    row: @Composable (record: T, buttons: (@Composable () -> Unit)?) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hint, style = MaterialTheme.typography.bodyMedium)
                if (state.hasFailed) {
                    Text(stringResource(Res.string.gearconfig_save_failed), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (state.active == null) {
            item { Loading() }
        } else {
            itemsIndexed(state.active, key = { _, record -> record.id }) { index, record ->
                row(record) {
                    MoveButtons(
                        name(record),
                        canMoveUp = index > 0 && !state.isSaving,
                        canMoveDown = index < state.active.lastIndex && !state.isSaving,
                        onMove = { onMove(record, it) },
                    )
                }
            }
        }
        if (state.archived.isNotEmpty()) {
            item {
                Text(
                    stringResource(Res.string.gearconfig_archived_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        items(state.archived, key = { it.id }) { row(it, null) }
    }
}

@Composable
private fun MoveButtons(
    name: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMove: (distance: Int) -> Unit,
) {
    Row {
        IconButton(onClick = { onMove(-1) }, enabled = canMoveUp) {
            Icon(painterResource(Res.drawable.ic_up), stringResource(Res.string.gearconfig_move_up, name))
        }
        IconButton(onClick = { onMove(1) }, enabled = canMoveDown) {
            Icon(painterResource(Res.drawable.ic_down), stringResource(Res.string.gearconfig_move_down, name))
        }
    }
}

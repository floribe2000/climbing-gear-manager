package com.floribe2000.climbinggear.client.inspections

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.account.api.Settings
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.SyncState
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.inspections.api.StartSessionRoute
import com.floribe2000.climbinggear.client.inventory.api.ItemStatuses
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.Kits
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** @property sessions those of the chosen inventory, null while loading */
internal data class SessionListState(
    val sessions: List<SessionProgress>? = null,
    val canAdd: Boolean = false,
    val sync: SyncState = SyncState(),
)

internal class SessionListViewModel(
    sessions: SessionRepository,
    inspections: InspectionRepository,
    statuses: ItemStatuses,
    inventories: Inventories,
    private val engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val owner: StateFlow<OwnerRef> = inventories.chosen

    val state: StateFlow<SessionListState> =
        combine(
            sessionsWithProgress(sessions, inspections, statuses),
            owner,
            engine.canEdit,
            engine.state,
        ) { all, chosen, canEdit, sync ->
            SessionListState(all.filter { it.session.owner == chosen }, canEdit, sync)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionListState())

    fun refresh() = engine.requestSync()
}

/** @property isLoading as long as this is true, a missing session does not mean that it does not exist */
internal data class SessionDetailState(
    val isLoading: Boolean = true,
    val progress: SessionProgress? = null,
    val canEdit: Boolean = false,
)

internal class SessionDetailViewModel(
    private val sessionId: String,
    private val sessions: SessionRepository,
    inspections: InspectionRepository,
    statuses: ItemStatuses,
    engine: SyncEngine,
    scope: CoroutineScope,
) : ViewModel(scope) {
    val state: StateFlow<SessionDetailState> =
        combine(
            sessionsWithProgress(sessions, inspections, statuses),
            engine.canEdit,
            engine.state,
        ) { all, canEdit, sync ->
            val progress = all.find { it.session.id == sessionId }
            SessionDetailState(isLoading = progress == null && sync.isFirstSync, progress, canEdit)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionDetailState())

    fun finish() {
        viewModelScope.launch { sessions.finish(sessionId) }
    }

    fun reopen() {
        viewModelScope.launch { sessions.reopen(sessionId) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            sessions.delete(sessionId)
            onDeleted()
        }
    }
}

/**
 * @property candidates the items that can be chosen, null while loading
 * @property shown those of [candidates] that fit the filter
 * @property showErrors whether the user has tried to start
 */
internal data class StartSessionState(
    val owner: OwnerRef,
    val today: LocalDate,
    val form: SessionForm,
    val filter: SessionFilter,
    val candidates: List<ItemWithStatus>?,
    val shown: List<ItemWithStatus>,
    val kits: List<Kit>,
    val showErrors: Boolean,
    val isChanged: Boolean,
    val canStart: Boolean,
)

/** Chooses what is checked in a new session. */
internal class StartSessionViewModel(
    route: StartSessionRoute,
    private val sessions: SessionRepository,
    statuses: ItemStatuses,
    kits: Kits,
    settings: Settings,
    private val inventories: Inventories,
    user: UserInfo,
    engine: SyncEngine,
    private val today: Today,
    private val savedState: SavedStateHandle,
    scope: CoroutineScope,
) : ViewModel(scope) {
    private data class Choices(
        val items: List<ItemWithStatus>,
        val kits: List<Kit>,
        val dueSoonWindowDays: Int,
        val canEdit: Boolean,
    )

    private val owner = route.clubId?.let(OwnerRef::club) ?: OwnerRef.user(user.id)
    private var form by mutableStateOf(
        savedState.get<String>(DRAFT)?.let { GearJson.decodeFromString<SessionForm>(it) } ?: SessionForm(),
    )
    private var filter by mutableStateOf(SessionFilter())
    private var choices by mutableStateOf<Choices?>(null)
    private var showErrors by mutableStateOf(false)
    private var isStarting by mutableStateOf(false)

    val state: StartSessionState
        get() =
            StartSessionState(
                owner = owner,
                today = today.value,
                form = selected(),
                filter = filter,
                candidates = choices?.items,
                shown =
                    choices
                        ?.let { filter.select(it.items, it.kits, dueUntil(today.value, it.dueSoonWindowDays)) }
                        .orEmpty(),
                kits = choices?.kits.orEmpty(),
                showErrors = showErrors,
                isChanged = form != SessionForm() && !isStarting,
                canStart = choices?.canEdit == true && !isStarting,
            )

    init {
        viewModelScope.launch {
            combine(
                statuses.allItemsWithStatus(),
                kits.allKits(),
                settings.dueSoonWindowDays,
                engine.canEdit,
            ) { items, allKits, dueSoonWindowDays, canEdit ->
                Choices(
                    items.filter { it.item.owner == owner && it.item.condition.canBeChecked }.sortedWith(itemsByModel),
                    allKits.filter { it.owner == owner },
                    dueSoonWindowDays,
                    canEdit,
                )
            }.collect { choices = it }
        }
    }

    /** An item can be retired or deleted on another device after it was selected here. */
    private fun selected(): SessionForm {
        val items = choices?.items ?: return form
        return form.copy(itemIds = items.map { it.item.id }.filterTo(mutableSetOf()) { it in form.itemIds })
    }

    fun change(update: (SessionForm) -> SessionForm) {
        form = update(form)
        savedState[DRAFT] = GearJson.encodeToString(form)
    }

    fun changeFilter(update: (SessionFilter) -> SessionFilter) {
        filter = update(filter)
    }

    /** @param suggestedTitle for users who have not entered one */
    fun start(
        suggestedTitle: String,
        onStarted: (sessionId: String) -> Unit,
    ) {
        val valid = selected()
        if (isStarting || choices == null) return
        if (!valid.isValid) {
            showErrors = true
            return
        }
        isStarting = true
        viewModelScope.launch {
            val id = sessions.start(owner, valid.title ?: suggestedTitle, valid.notes, valid.itemIds.toList())
            // The list has to show what was added, also if this page was opened without the list.
            inventories.choose(owner.clubId)
            onStarted(id)
        }
    }

    private companion object {
        const val DRAFT = "draft"
    }
}

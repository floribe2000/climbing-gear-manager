package com.floribe2000.climbinggear.client.inventory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.time.Clock

/**
 * @property items those that fit [query] and can be chosen, null while loading. Retired ones are only for kits that
 * already contain them.
 * @property selectedCount without items that have been deleted
 * @property showErrors whether the user has tried to save
 * @property isDeleted the kit cannot be saved, because it was deleted on another device
 */
data class KitEditorState(
    val form: KitForm,
    val query: String,
    val items: List<ItemWithStatus>?,
    val selectedCount: Int,
    val showErrors: Boolean,
    val isChanged: Boolean,
    val canSave: Boolean,
    val isDeleted: Boolean,
)

/**
 * Creates a kit, or edits an existing one.
 *
 * @param kitId null to create a new kit
 */
class KitEditorViewModel(
    private val kitId: String?,
    private val kits: KitRepository,
    inventory: InventoryRepository,
    materials: MaterialQueries,
    private val user: UserInfo,
    private val engine: SyncEngine,
    private val savedState: SavedStateHandle,
    today: Today,
    scope: CoroutineScope,
    private val clock: Clock = Clock.System,
) : ViewModel(scope) {
    private data class Editing(
        val initial: KitForm,
        val form: KitForm = initial,
        val isDeleted: Boolean = false,
        val showErrors: Boolean = false,
        val isSaving: Boolean = false,
    )

    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    private var editing by mutableStateOf(restoreDraft() ?: if (kitId == null) Editing(KitForm()) else null)
    private var query by mutableStateOf("")
    private var items by mutableStateOf<List<ItemWithStatus>?>(null)
    private var canEdit by mutableStateOf(false)

    /** Whether the kit to edit does not exist. */
    var isMissing by mutableStateOf(false)
        private set

    /** Null while the kit is loading. */
    val state: KitEditorState?
        get() =
            editing?.let { editing ->
                val selected = editing.form.itemIds.toSet()
                val mine = selected + editing.initial.itemIds
                KitEditorState(
                    form = editing.form,
                    query = query,
                    items =
                        items?.filter { (item) ->
                            item.matches(query) && (item.condition != Condition.RETIRED || item.id in mine)
                        },
                    selectedCount = items.orEmpty().count { it.item.id in selected },
                    showErrors = editing.showErrors,
                    isChanged = editing.form != editing.initial && !editing.isSaving,
                    canSave = canEdit && !editing.isSaving,
                    isDeleted = editing.isDeleted,
                )
            }

    init {
        viewModelScope.launch {
            combine(itemsWithStatus(inventory, materials, today), engine.canEdit, ::Pair).collect { (all, allowed) ->
                items = ItemListOptions().select(all)
                canEdit = allowed
            }
        }
        if (kitId != null && editing == null) {
            viewModelScope.launch {
                val kit = kits.kits().map { all -> all.find { it.id == kitId } }
                editing = Editing(engine.firstOf(kit) { isMissing = it }.toForm())
            }
        }
    }

    fun search(text: String) {
        query = text
    }

    fun change(update: (KitForm) -> KitForm) {
        val changed = editing?.let { it.copy(form = update(it.form)) } ?: return
        editing = changed
        savedState[DRAFT] = GearJson.encodeToString(Draft(changed.initial, changed.form))
    }

    /** What the user had entered before Android ended the app in the background. */
    private fun restoreDraft(): Editing? =
        savedState
            .get<String>(DRAFT)
            ?.let { GearJson.decodeFromString<Draft>(it) }
            ?.let { Editing(it.initial, it.form) }

    /** Saves the kit if everything is valid, otherwise shows what is wrong. */
    fun save(onSaved: () -> Unit) {
        val current = editing ?: return
        if (current.isSaving) return
        if (!current.form.isValid) {
            editing = current.copy(showErrors = true)
            return
        }
        editing = current.copy(isSaving = true)
        viewModelScope.launch {
            if (store(current)) onSaved() else editing = current.copy(isDeleted = true)
        }
    }

    /** Returns false if the edited kit has been deleted on another device in the meantime. */
    private suspend fun store(editing: Editing): Boolean {
        if (kitId != null) return kits.update(kitId) { editing.form.applyTo(it, editing.initial) }
        kits.add(editing.form.toNewKit(OwnerRef.user(user.id), clock.now()))
        return true
    }

    @Serializable
    private class Draft(
        val initial: KitForm,
        val form: KitForm,
    )

    private companion object {
        const val DRAFT = "draft"
    }
}

package com.floribe2000.climbinggear.client.inventory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.clubs.api.Inventories
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.firstOf
import com.floribe2000.climbinggear.client.core.ui.Today
import com.floribe2000.climbinggear.client.gearconfig.api.MaterialQueries
import com.floribe2000.climbinggear.client.inventory.api.ItemWithStatus
import com.floribe2000.climbinggear.client.inventory.api.KitEditorRoute
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.time.Clock

/**
 * @property owner who the kit belongs to
 * @property items those of the same owner that fit [query] and can be chosen, null while loading. Retired ones are only
 * for kits that already contain them.
 * @property selectedCount without items that have been deleted
 * @property showErrors whether the user has tried to save
 * @property isDeleted the kit cannot be saved, because it was deleted on another device
 */
data class KitEditorState(
    val owner: OwnerRef,
    val form: KitForm,
    val query: String,
    val items: List<ItemWithStatus>?,
    val selectedCount: Int,
    val showErrors: Boolean,
    val isChanged: Boolean,
    val canSave: Boolean,
    val isDeleted: Boolean,
)

/** Creates a kit, or edits an existing one. */
class KitEditorViewModel(
    route: KitEditorRoute,
    private val kits: KitRepository,
    inventory: InventoryRepository,
    materials: MaterialQueries,
    private val inventories: Inventories,
    user: UserInfo,
    private val engine: SyncEngine,
    private val savedState: SavedStateHandle,
    today: Today,
    scope: CoroutineScope,
    private val clock: Clock = Clock.System,
) : ViewModel(scope) {
    private val kitId = route.id
    private val user = OwnerRef.user(user.id)
    private val newOwner = route.clubId?.let(OwnerRef::club) ?: this.user

    private data class Editing(
        val owner: OwnerRef,
        val initial: KitForm,
        val form: KitForm = initial,
        val isDeleted: Boolean = false,
        val showErrors: Boolean = false,
        val isSaving: Boolean = false,
    )

    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    private var editing by mutableStateOf(restoreDraft() ?: if (kitId == null) Editing(newOwner, KitForm()) else null)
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
                    owner = editing.owner,
                    form = editing.form,
                    query = query,
                    items = items?.filter { it.item.canBeChosen(editing.owner, mine) },
                    selectedCount = items.orEmpty().count { it.item.id in selected },
                    showErrors = editing.showErrors,
                    isChanged = editing.form != editing.initial && !editing.isSaving,
                    canSave = canEdit && !editing.isSaving,
                    isDeleted = editing.isDeleted,
                )
            }

    /** @param mine the items that the kit contains or contained, which may stay in it although they are retired */
    private fun GearItem.canBeChosen(
        kitOwner: OwnerRef,
        mine: Set<String>,
    ) = owner == kitOwner && matches(query) && (condition != Condition.RETIRED || id in mine)

    init {
        viewModelScope.launch {
            val allItems = itemsWithStatus(inventory.allItems(), materials, today)
            combine(allItems, engine.canEdit, ::Pair).collect { (all, allowed) ->
                items = ItemListOptions().select(all)
                canEdit = allowed
            }
        }
        if (kitId != null && editing == null) {
            viewModelScope.launch {
                val kit = engine.firstOf(kits.allKits().map { all -> all.find { it.id == kitId } }) { isMissing = it }
                editing = Editing(kit.owner, kit.toForm())
            }
        }
    }

    fun search(text: String) {
        query = text
    }

    fun change(update: (KitForm) -> KitForm) {
        val changed = editing?.let { it.copy(form = update(it.form)) } ?: return
        editing = changed
        savedState[DRAFT] = GearJson.encodeToString(Draft(changed.initial, changed.form, changed.owner))
    }

    /** What the user had entered before Android ended the app in the background. */
    private fun restoreDraft(): Editing? =
        savedState
            .get<String>(DRAFT)
            ?.let { GearJson.decodeFromString<Draft>(it) }
            ?.let { Editing(it.owner ?: user, it.initial, it.form) }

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
        kits.add(editing.form.toNewKit(editing.owner, clock.now()))
        // The list has to show what was added, also if this page was opened without the list.
        inventories.choose(editing.owner.clubId)
        return true
    }

    /** @property owner null if an app version without clubs has stored the draft */
    @Serializable
    private class Draft(
        val initial: KitForm,
        val form: KitForm,
        val owner: OwnerRef? = null,
    )

    private companion object {
        const val DRAFT = "draft"
    }
}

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
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.TagIds
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlin.time.Clock

/**
 * @property errors empty until the user has tried to save
 * @property hasDuplicateTag another item has the same tag id. Allowed, but usually a mistake.
 * @property isDeleted the item cannot be saved, because it was deleted on another device
 * @property materials those that can be chosen, null while loading
 */
data class ItemEditorState(
    val form: ItemForm,
    val errors: Set<ItemFormError>,
    val hasDuplicateTag: Boolean,
    val isChanged: Boolean,
    val materials: List<Material>?,
    val canSave: Boolean,
    val latestDate: LocalDate,
    val isDeleted: Boolean,
)

/** Creates an item, possibly as a copy of another one, or edits an existing one. */
class ItemEditorViewModel(
    route: ItemEditorRoute,
    private val repository: InventoryRepository,
    private val materials: MaterialQueries,
    private val user: UserInfo,
    engine: SyncEngine,
    private val savedState: SavedStateHandle,
    private val today: Today,
    scope: CoroutineScope,
    private val clock: Clock = Clock.System,
) : ViewModel(scope) {
    private val itemId = route.id
    private val sourceId = route.id ?: route.copyOf

    private data class Editing(
        val initial: ItemForm,
        val form: ItemForm = initial,
        val isDeleted: Boolean = false,
        val showErrors: Boolean = false,
        val isSaving: Boolean = false,
    )

    private data class Surroundings(
        val otherTags: Set<String> = emptySet(),
        val materials: List<Material>? = null,
        val canEdit: Boolean = false,
    )

    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    private var editing by mutableStateOf(restoreDraft() ?: if (sourceId == null) Editing(ItemForm()) else null)
    private var surroundings by mutableStateOf(Surroundings())

    /** Null while the item to edit or to copy is loading. */
    val state: ItemEditorState?
        get() =
            editing?.let { editing ->
                ItemEditorState(
                    form = editing.form,
                    errors = if (editing.showErrors) editing.form.errors() else emptySet(),
                    hasDuplicateTag = TagIds.normalise(editing.form.tagId) in surroundings.otherTags,
                    isChanged = editing.form != editing.initial && !editing.isSaving,
                    materials = surroundings.materials?.filter { !it.archived || it.id == editing.initial.materialId },
                    canSave = surroundings.canEdit && !editing.isSaving,
                    latestDate = today.value,
                    isDeleted = editing.isDeleted,
                )
            }

    init {
        val otherTags =
            repository.items().map { items -> items.filter { it.id != itemId }.mapTo(mutableSetOf()) { it.tagId } }
        viewModelScope.launch {
            combine(otherTags, materials.materials(), engine.canEdit, ::Surroundings).collect { surroundings = it }
        }
        if (sourceId != null && editing == null) {
            viewModelScope.launch {
                val source = repository.item(sourceId).filterNotNull().first()
                editing =
                    Editing(if (itemId == null) source.toFormOfCopy().withoutOldMaterial() else source.toForm())
            }
        }
    }

    /** Archived materials are only for items that already have them, so the user has to choose another one. */
    private suspend fun ItemForm.withoutOldMaterial(): ItemForm {
        val canStay = materials.materials().first().any { it.id == materialId && !it.archived }
        return if (canStay) this else copy(materialId = null)
    }

    fun change(update: (ItemForm) -> ItemForm) {
        val changed = editing?.let { it.copy(form = update(it.form)) } ?: return
        editing = changed
        savedState[DRAFT] = GearJson.encodeToString(Draft(changed.initial, changed.form))
    }

    /** What the user had entered before Android ended the app in the background. */
    private fun restoreDraft(): Editing? =
        savedState
            .get<String>(
                DRAFT,
            )?.let { GearJson.decodeFromString<Draft>(it) }
            ?.let { Editing(it.initial, it.form) }

    /** Saves the item if everything is valid, otherwise shows what is wrong. */
    fun save(onSaved: (id: String) -> Unit) {
        val current = editing ?: return
        if (current.isSaving) return
        if (current.form.errors().isNotEmpty()) {
            editing = current.copy(showErrors = true)
            return
        }
        editing = current.copy(isSaving = true)
        viewModelScope.launch {
            val savedId = store(current)
            if (savedId != null) onSaved(savedId) else editing = current.copy(isDeleted = true)
        }
    }

    /** Returns the id of the item, or null if it has been deleted on another device in the meantime. */
    private suspend fun store(editing: Editing): String? {
        if (itemId != null) {
            val exists = repository.update(itemId) { editing.form.applyTo(it, editing.initial, today.value) }
            return itemId.takeIf { exists }
        }
        val item = editing.form.toNewItem(OwnerRef.user(user.id), clock.now(), today.value)
        repository.add(item)
        return item.id
    }

    @Serializable
    private class Draft(
        val initial: ItemForm,
        val form: ItemForm,
    )

    private companion object {
        const val DRAFT = "draft"
    }
}

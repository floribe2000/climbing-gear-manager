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
import com.floribe2000.climbinggear.client.inventory.api.ItemEditorRoute
import com.floribe2000.climbinggear.contract.account.UserInfo
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.allTagIds
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlin.time.Clock

/**
 * @property owner who the item belongs to
 * @property errors empty until the user has tried to save
 * @property invalidAttributes keys of the attributes that are part of [errors]
 * @property partErrors by the id of the part, are part of [errors] as well
 * @property tagIds of the item, or of all items that will be created
 * @property duplicateTags those of [tagIds] that another item of the same owner already has. Allowed, but usually a
 * mistake.
 * @property partsWithDuplicateTag the ids of the parts whose tag is used more than once, like [duplicateTags]
 * @property isDeleted the item cannot be saved, because it was deleted on another device
 * @property materials those that can be chosen, null while loading
 */
data class ItemEditorState(
    val owner: OwnerRef,
    val form: ItemForm,
    val errors: Set<ItemFormError>,
    val invalidAttributes: Set<String>,
    val partErrors: Map<String, Set<PartFormError>>,
    val tagIds: List<String>,
    val duplicateTags: List<String>,
    val partsWithDuplicateTag: Set<String>,
    val isChanged: Boolean,
    val materials: List<Material>?,
    val canSave: Boolean,
    val latestDate: LocalDate,
    val isDeleted: Boolean,
) {
    val material: Material? get() = materialOf(form.materialId)

    fun materialOf(id: String?): Material? = materials?.find { it.id == id }
}

/** Creates one or several items, possibly as copies of another one or from one of its parts, or edits an item. */
class ItemEditorViewModel(
    route: ItemEditorRoute,
    private val repository: InventoryRepository,
    private val materials: MaterialQueries,
    private val inventories: Inventories,
    user: UserInfo,
    private val engine: SyncEngine,
    private val savedState: SavedStateHandle,
    private val today: Today,
    scope: CoroutineScope,
    private val clock: Clock = Clock.System,
) : ViewModel(scope) {
    private val itemId = route.id
    private val sourceId = route.id ?: route.copyOf
    private val partId = route.partId
    private val user = OwnerRef.user(user.id)
    private val newOwner = route.clubId?.let(OwnerRef::club) ?: this.user

    private data class Editing(
        val owner: OwnerRef,
        val initial: ItemForm,
        val form: ItemForm = initial,
        val isDeleted: Boolean = false,
        val showErrors: Boolean = false,
        val isSaving: Boolean = false,
    )

    /** Values that may stay although this app does not accept them. The server checks new items completely. */
    private val Editing.accepted get() = if (itemId == null) ItemForm() else initial

    private data class Surroundings(
        val otherTags: Map<OwnerRef, Set<String>> = emptyMap(),
        val materials: List<Material>? = null,
        val canEdit: Boolean = false,
    )

    // Compose state instead of a flow, because text fields lose the cursor if their text comes back late.
    private var editing by mutableStateOf(
        restoreDraft() ?: if (sourceId == null) Editing(newOwner, ItemForm()) else null,
    )
    private var surroundings by mutableStateOf(Surroundings())

    /** Whether the item to edit or to copy does not exist. */
    var isMissing by mutableStateOf(false)
        private set

    /** Null while the item to edit or to copy is loading. */
    val state: ItemEditorState?
        get() =
            editing?.let { editing ->
                val tagIds = editing.form.tagIds().orEmpty()
                val otherTags = surroundings.otherTags[editing.owner].orEmpty()
                val materialsBefore = editing.initial.parts.map { it.materialId } + editing.initial.materialId
                ItemEditorState(
                    owner = editing.owner,
                    form = editing.form,
                    errors = if (editing.showErrors) editing.form.errors(editing.accepted) else emptySet(),
                    invalidAttributes =
                        if (editing.showErrors) editing.form.invalidAttributes(editing.accepted) else emptySet(),
                    partErrors = if (editing.showErrors) editing.form.partErrors(editing.accepted) else emptyMap(),
                    tagIds = tagIds,
                    duplicateTags = tagIds.filter { it in otherTags },
                    partsWithDuplicateTag = editing.form.partsWithTagOf(otherTags),
                    isChanged = editing.form != editing.initial && !editing.isSaving,
                    materials = surroundings.materials?.filter { !it.archived || it.id in materialsBefore },
                    canSave = surroundings.canEdit && !editing.isSaving,
                    latestDate = today.value,
                    isDeleted = editing.isDeleted,
                )
            }

    init {
        val otherTags =
            repository.allItems().map { items ->
                items
                    .filter { it.id != itemId }
                    // The part that becomes an item still belongs to the other one.
                    .map { it.withoutPart(partId) }
                    .groupBy { it.owner }
                    .mapValues { (_, others) -> others.flatMap { it.allTagIds }.toSet() }
            }
        viewModelScope.launch {
            combine(otherTags, materials.materials(), engine.canEdit, ::Surroundings).collect { surroundings = it }
        }
        if (sourceId != null && editing == null) {
            viewModelScope.launch {
                val forms = repository.item(sourceId).map { item -> item?.let { formOf(it) }?.let { item.owner to it } }
                val (owner, form) = engine.firstOf(forms) { isMissing = it }
                editing = Editing(owner, form)
            }
        }
    }

    /** Null if the part does not exist any more. */
    private suspend fun formOf(source: GearItem): ItemForm? =
        when {
            itemId != null -> source.toForm()
            partId != null -> source.toFormOfPart(partId)
            else -> source.toFormOfCopy().withoutOldMaterial()
        }

    /** Archived materials are only for items that already have them, so the user has to choose another one. */
    private suspend fun ItemForm.withoutOldMaterial(): ItemForm {
        val current =
            materials
                .materials()
                .first()
                .filter { !it.archived }
                .map { it.id }
                .toSet()
        return copy(
            materialId = materialId.takeIf { it in current },
            parts = parts.map { part -> part.copy(materialId = part.materialId.takeIf { it in current }) },
        )
    }

    fun change(update: (ItemForm) -> ItemForm) {
        val changed = editing?.let { it.copy(form = update(it.form)) } ?: return
        editing = changed
        savedState[DRAFT] = GearJson.encodeToString(Draft(changed.initial, changed.form, changed.owner))
    }

    /** What the user had entered before Android ended the app in the background. */
    private fun restoreDraft(): Editing? =
        savedState
            .get<String>(
                DRAFT,
            )?.let { GearJson.decodeFromString<Draft>(it) }
            ?.let { Editing(it.owner ?: user, it.initial, it.form) }

    /** Saves the item if everything is valid, otherwise shows what is wrong. */
    fun save(onSaved: (ids: List<String>) -> Unit) {
        val current = editing ?: return
        if (current.isSaving) return
        if (current.form.errors(current.accepted).isNotEmpty()) {
            editing = current.copy(showErrors = true)
            return
        }
        editing = current.copy(isSaving = true)
        viewModelScope.launch {
            val savedIds = store(current)
            if (savedIds != null) onSaved(savedIds) else editing = current.copy(isDeleted = true)
        }
    }

    /** Returns the ids of the items, or null if the edited one has been deleted on another device in the meantime. */
    private suspend fun store(editing: Editing): List<String>? {
        if (itemId != null) {
            val exists = repository.update(itemId) { editing.form.applyTo(it, editing.initial, today.value) }
            return if (exists) listOf(itemId) else null
        }
        val items = editing.form.toNewItems(editing.owner, clock.now(), today.value)
        if (partId != null && sourceId != null) {
            // With the id of the part, earlier checks still say what was answered about it.
            val item = items.single().copy(id = partId)
            return if (repository.separate(item, partId, from = sourceId)) listOf(partId) else null
        }
        repository.add(items)
        // The list has to show what was added, also if this page was opened without the list.
        inventories.choose(editing.owner.clubId)
        return items.map { it.id }
    }

    /** @property owner null if an app version without clubs has stored the draft */
    @Serializable
    private class Draft(
        val initial: ItemForm,
        val form: ItemForm,
        val owner: OwnerRef? = null,
    )

    private companion object {
        const val DRAFT = "draft"
    }
}

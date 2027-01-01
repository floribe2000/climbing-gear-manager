package com.floribe2000.climbinggear.client.gearconfig

import androidx.lifecycle.viewModelScope
import com.floribe2000.climbinggear.client.core.sync.SyncEngine
import com.floribe2000.climbinggear.client.core.sync.firstOf
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.core.Ids
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** All materials, for the admins who maintain them. */
internal class MaterialListViewModel(
    repository: GearConfigRepository,
    engine: SyncEngine,
    scope: CoroutineScope,
) : ConfigListViewModel<Material>(
        records = repository.materials(),
        engine = engine,
        scope = scope,
        save = repository::saveMaterials,
        withSortOrder = { material, sortOrder -> material.copy(sortOrder = sortOrder) },
    )

/** @param materialId null to create a new material */
internal class MaterialEditorViewModel(
    private val materialId: String?,
    private val repository: GearConfigRepository,
    private val engine: SyncEngine,
    scope: CoroutineScope,
    private val clock: Clock = Clock.System,
) : ConfigEditorViewModel<MaterialForm>(scope) {
    init {
        if (materialId == null) {
            draft = ConfigDraft(MaterialForm())
        } else {
            viewModelScope.launch {
                val material =
                    engine.firstOf(repository.materials().map { all -> all.find { it.id == materialId } }) {
                        isMissing =
                            it
                    }
                draft = ConfigDraft(material.toForm())
            }
        }
    }

    override fun isValid(form: MaterialForm): Boolean = form.errors.isEmpty()

    override suspend fun store(draft: ConfigDraft<MaterialForm>) {
        val all = repository.materials().first()
        val material =
            all.find { it.id == materialId } ?: Material(
                id = materialId ?: Ids.new(),
                name = "",
                sortOrder = all.nextSortOrder(),
                updatedAt = clock.now(),
            )
        repository.saveMaterials(listOf(draft.form.applyTo(material, draft.initial)))
        engine.requestSync()
    }
}

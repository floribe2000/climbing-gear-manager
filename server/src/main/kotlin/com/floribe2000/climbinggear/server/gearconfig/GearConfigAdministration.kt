package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.core.sync.SyncRecord
import com.floribe2000.climbinggear.server.core.ConflictException
import com.floribe2000.climbinggear.server.core.logging.logger
import com.floribe2000.climbinggear.server.core.sync.StoredRecord
import com.floribe2000.climbinggear.server.core.sync.SyncService
import com.floribe2000.climbinggear.server.core.sync.SyncTable
import kotlin.time.Instant

/**
 * Changes what is the same for everybody. Whether the user may do that, and whether the values are valid, has to be
 * checked before.
 */
class GearConfigAdministration(
    private val sync: SyncService,
) {
    /** Returns the materials as they are stored now. */
    suspend fun saveMaterials(
        principal: Principal,
        materials: List<Material>,
    ): List<Material> =
        save(principal, Material.ENTITY, MaterialsTable, materials) { copy(updatedAt = it, deletedAt = null) }

    /** Returns the questions as they are stored now. */
    suspend fun saveQuestions(
        principal: Principal,
        questions: List<ChecklistQuestion>,
    ): List<ChecklistQuestion> =
        save(principal, ChecklistQuestion.ENTITY, QuestionsTable, questions) { copy(updatedAt = it, deletedAt = null) }

    /**
     * What stays the same is not written, so clients do not load it again.
     *
     * If another admin has changed one of the records since this one has loaded it, nothing is saved. Otherwise a list
     * that is only sorted could bring back an old check interval for everybody.
     *
     * @param changedAt the record with this time instead of the one that the client sent
     */
    private suspend fun <T : SyncRecord> save(
        principal: Principal,
        entity: SyncEntity,
        table: SyncTable<T>,
        records: List<T>,
        changedAt: T.(Instant) -> T,
    ): List<T> =
        sync
            .write(principal) { write ->
                records.map { record ->
                    val stored = table.find(record.id)?.record
                    if (stored != null && record.changedAt(stored.updatedAt) == stored) return@map stored
                    if (stored != null && record.updatedAt != stored.updatedAt) throw ConflictException()
                    val (time, serverSeq) = write.stamp(entity, record.id, stored?.updatedAt)
                    val changed = StoredRecord(record.changedAt(time), serverSeq)
                    if (stored == null) table.insert(changed) else table.update(changed)
                    changed.record
                }
            }.also { log.i { "An admin saved ${records.size} records of the kind ${entity.name}" } }

    private companion object {
        val log = logger<GearConfigAdministration>()
    }
}

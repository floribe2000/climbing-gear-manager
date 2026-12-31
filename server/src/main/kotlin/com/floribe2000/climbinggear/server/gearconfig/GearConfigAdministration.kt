package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.server.core.logging.logger
import com.floribe2000.climbinggear.server.core.sync.StoredRecord
import com.floribe2000.climbinggear.server.core.sync.SyncService
import com.floribe2000.climbinggear.server.core.sync.SyncWrite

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
        sync
            .write(principal) { write -> materials.map { save(write, it) } }
            .also { log.i { "An admin saved ${materials.size} materials" } }

    /** What stays the same is not written, so clients do not load it again. */
    private fun save(
        write: SyncWrite,
        material: Material,
    ): Material {
        val stored = MaterialsTable.find(material.id)?.record
        val current = stored?.let { material.copy(updatedAt = it.updatedAt, deletedAt = null) }
        if (stored != null && stored == current) return stored
        val (time, serverSeq) = write.stamp(Material.ENTITY, material.id, stored?.updatedAt)
        val changed = material.copy(updatedAt = time, deletedAt = null)
        if (stored == null) {
            MaterialsTable.insert(StoredRecord(changed, serverSeq))
        } else {
            MaterialsTable.update(StoredRecord(changed, serverSeq))
        }
        return changed
    }

    private companion object {
        val log = logger<GearConfigAdministration>()
    }
}

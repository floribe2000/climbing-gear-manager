package com.floribe2000.climbinggear.contract.export

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.contract.inventory.materialIds
import kotlinx.serialization.Serializable
import kotlin.time.Instant

object ExportApi {
    const val EXPORT_PATH = "/api/v1/export"
}

/**
 * All gear in one file, as JSON written with `GearJson`. App and server write the same format.
 *
 * The file can be read without the app, because it also contains the material of every item. What was deleted is not in
 * it, including the inspections of deleted items. A kit or a session can still name such an item. The questions of the
 * inspections are not listed on their own, because every answer contains the question as it was asked.
 *
 * An older app writes `UNKNOWN` for values that a newer one has added, for example a category. The file of the server
 * always has the real value.
 *
 * @property formatVersion raised if a program that reads older files would misunderstand the new ones
 * @property materials only those that an item or one of its parts is made of
 */
@Serializable
data class GearExport(
    val formatVersion: Int = FORMAT_VERSION,
    val exportedAt: Instant,
    val materials: List<Material>,
    val items: List<GearItem>,
    val kits: List<Kit>,
    val inspections: List<Inspection>,
    val sessions: List<InspectionSession> = emptyList(),
) {
    companion object {
        const val FORMAT_VERSION = 1

        /** Leaves out materials and inspections that do not belong to any of the [items]. */
        fun of(
            exportedAt: Instant,
            materials: List<Material>,
            items: List<GearItem>,
            kits: List<Kit>,
            inspections: List<Inspection>,
            sessions: List<InspectionSession>,
        ): GearExport {
            val itemIds = items.map { it.id }.toSet()
            val materialIds = items.flatMap { it.materialIds }.toSet()
            return GearExport(
                exportedAt = exportedAt,
                materials = materials.filter { it.id in materialIds },
                items = items,
                kits = kits,
                inspections = inspections.filter { it.itemId in itemIds }.sortedBy { it.inspectedAt },
                sessions = sessions.sortedBy { it.startedAt },
            )
        }
    }
}

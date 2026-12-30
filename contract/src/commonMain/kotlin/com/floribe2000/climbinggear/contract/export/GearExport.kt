package com.floribe2000.climbinggear.contract.export

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import kotlinx.serialization.Serializable
import kotlin.time.Instant

object ExportApi {
    const val EXPORT_PATH = "/api/v1/export"
}

/**
 * A complete copy of the gear in one file, as JSON written with `GearJson`. App and server write the same format.
 *
 * It can be read without the app: every id that a record refers to is in the file too, apart from the people who
 * inspected something and items of a kit that have been deleted.
 *
 * @property formatVersion raised if a program that reads older files would misunderstand the new ones
 * @property materials only those that an item is made of
 */
@Serializable
data class GearExport(
    val formatVersion: Int = FORMAT_VERSION,
    val exportedAt: Instant,
    val materials: List<Material>,
    val items: List<GearItem>,
    val kits: List<Kit>,
    val inspections: List<Inspection>,
) {
    companion object {
        const val FORMAT_VERSION = 1

        /** Leaves out whatever does not belong to one of the [items], such as inspections of deleted ones. */
        fun of(
            exportedAt: Instant,
            materials: List<Material>,
            items: List<GearItem>,
            kits: List<Kit>,
            inspections: List<Inspection>,
        ): GearExport {
            val itemIds = items.map { it.id }.toSet()
            val materialIds = items.map { it.materialId }.toSet()
            return GearExport(
                exportedAt = exportedAt,
                materials = materials.filter { it.id in materialIds },
                items = items,
                kits = kits,
                inspections = inspections.filter { it.itemId in itemIds }.sortedBy { it.inspectedAt },
            )
        }
    }
}

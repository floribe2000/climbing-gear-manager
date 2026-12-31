package com.floribe2000.climbinggear.server.export

import com.floribe2000.climbinggear.contract.export.ExportApi
import com.floribe2000.climbinggear.contract.export.GearExport
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.server.core.auth.asSignedInUser
import com.floribe2000.climbinggear.server.core.sync.SyncService
import io.ktor.http.CacheControl
import io.ktor.http.HttpHeaders
import io.ktor.server.response.cacheControl
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Clock

private const val FILE_NAME = "climbing-gear.json"

/** The own gear of a user, for people and programs without the app. A browser saves it as a file. */
fun Route.exportRoutes(sync: SyncService) {
    get(ExportApi.EXPORT_PATH) {
        call.asSignedInUser { user ->
            // The browser must not keep a copy on a shared computer.
            call.response.cacheControl(CacheControl.NoStore(null))
            call.response.header(HttpHeaders.ContentDisposition, "attachment; filename=\"$FILE_NAME\"")
            call.respond(sync.export(OwnerRef.user(user.principal.userId)))
        }
    }
}

/** Reads what a new device would get, so the file contains the same as one from the app. */
private suspend fun SyncService.export(owner: OwnerRef): GearExport {
    val records = mutableMapOf<Pair<String, String>, JsonObject>()
    var since = SyncApi.INITIAL_CURSOR
    do {
        val page = pull(owner, since, SyncApi.PULL_LIMIT)
        page.changes.forEach { change ->
            // A record that is changed while the pages are read comes a second time.
            change.record?.let { records[change.entity to it.getValue("id").jsonPrimitive.content] = it }
            change.tombstone?.let { records.remove(change.entity to it.id) }
        }
        since = page.next
    } while (page.hasMore)

    fun <T> all(
        entity: SyncEntity,
        serializer: KSerializer<T>,
    ) = records.filterKeys { it.first == entity.name }.values.map { GearJson.decodeFromJsonElement(serializer, it) }
    return GearExport.of(
        exportedAt = Clock.System.now(),
        materials = all(Material.ENTITY, Material.serializer()),
        items = all(GearItem.ENTITY, GearItem.serializer()),
        kits = all(Kit.ENTITY, Kit.serializer()),
        inspections = all(Inspection.ENTITY, Inspection.serializer()),
        sessions = all(InspectionSession.ENTITY, InspectionSession.serializer()),
    )
}

package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.GearConfigApi
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.MaterialList
import com.floribe2000.climbinggear.contract.gearconfig.MaterialRules
import com.floribe2000.climbinggear.core.ownership.AccessPolicy
import com.floribe2000.climbinggear.server.core.auth.asPermittedUser
import com.floribe2000.climbinggear.server.core.sync.isStorable
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.put

fun Route.gearConfigRoutes(administration: GearConfigAdministration) {
    put(GearConfigApi.ADMIN_MATERIALS_PATH) {
        call.asPermittedUser(AccessPolicy::canWriteGlobalConfig) { principal ->
            val materials = call.receive<MaterialList>().materials
            if (materials.size > MaterialList.MAX_SIZE || !materials.all { it.isValid() }) {
                throw BadRequestException("Invalid materials")
            }
            call.respond(MaterialList(administration.saveMaterials(principal, materials)))
        }
    }
}

private fun Material.isValid() =
    MaterialRules.problems(this).isEmpty() && name.isStorable() && description.orEmpty().isStorable()

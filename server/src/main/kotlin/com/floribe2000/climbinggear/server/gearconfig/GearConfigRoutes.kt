package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.GearConfigApi
import com.floribe2000.climbinggear.contract.gearconfig.MaterialList
import com.floribe2000.climbinggear.contract.gearconfig.MaterialRules
import com.floribe2000.climbinggear.contract.gearconfig.QuestionList
import com.floribe2000.climbinggear.contract.gearconfig.QuestionRules
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.AccessPolicy
import com.floribe2000.climbinggear.server.core.auth.asPermittedUser
import com.floribe2000.climbinggear.server.core.sync.hasStorableTexts
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.put
import kotlinx.serialization.json.encodeToJsonElement

fun Route.gearConfigRoutes(administration: GearConfigAdministration) {
    put(GearConfigApi.ADMIN_MATERIALS_PATH) {
        call.asPermittedUser(AccessPolicy::canWriteGlobalConfig) { principal ->
            val list = call.receive<MaterialList>()
            val areValid = list.materials.all { MaterialRules.problems(it).isEmpty() }
            requireValid(areValid && list.materials.size <= MaterialList.MAX_SIZE && list.isStorable())
            call.respond(MaterialList(administration.saveMaterials(principal, list.materials)))
        }
    }
    put(GearConfigApi.ADMIN_QUESTIONS_PATH) {
        call.asPermittedUser(AccessPolicy::canWriteGlobalConfig) { principal ->
            val list = call.receive<QuestionList>()
            val areValid = list.questions.all { QuestionRules.problems(it).isEmpty() }
            requireValid(areValid && list.questions.size <= QuestionList.MAX_SIZE && list.isStorable())
            call.respond(QuestionList(administration.saveQuestions(principal, list.questions)))
        }
    }
}

private fun requireValid(isValid: Boolean) {
    if (!isValid) throw BadRequestException("Invalid records")
}

private inline fun <reified T> T.isStorable() = GearJson.encodeToJsonElement(this).hasStorableTexts()

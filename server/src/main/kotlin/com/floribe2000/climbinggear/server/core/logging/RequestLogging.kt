package com.floribe2000.climbinggear.server.core.logging

import com.floribe2000.climbinggear.server.core.LIVENESS_PATH
import com.floribe2000.climbinggear.server.core.READINESS_PATH
import com.floribe2000.climbinggear.server.core.auth.signedInUserId
import io.ktor.http.HttpHeaders
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.callid.callIdMdc
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.request.header
import io.ktor.server.request.path
import org.slf4j.event.Level
import kotlin.uuid.Uuid

const val USER_ID_FIELD = "userId"

private val validCallId = Regex("[A-Za-z0-9-]{1,64}")
private val probes = setOf(LIVENESS_PATH, READINESS_PATH)

/** One line per request. Everything logged while it is handled carries the same `callId`, which the client also gets. */
fun Application.installRequestLogging() {
    install(CallId) {
        retrieve { call -> call.request.header(HttpHeaders.XRequestId)?.takeIf(validCallId::matches) }
        generate { Uuid.random().toString() }
        replyToHeader(HttpHeaders.XRequestId)
    }
    install(CallLogging) {
        level = Level.INFO
        filter { call -> call.request.path() !in probes }
        callIdMdc("callId")
        mdc(USER_ID_FIELD) { call -> call.signedInUserId }
        disableDefaultColors()
    }
}

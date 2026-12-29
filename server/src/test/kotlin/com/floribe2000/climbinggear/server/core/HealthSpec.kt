package com.floribe2000.climbinggear.server.core

import com.floribe2000.climbinggear.server.shell.module
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication

class HealthSpec :
    FunSpec({
        test("the liveness probe answers without a login") {
            testApplication {
                application { module() }

                client.get("/healthz").status shouldBe HttpStatusCode.OK
            }
        }
    })

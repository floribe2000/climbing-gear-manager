package com.floribe2000.climbinggear.server.core

import com.floribe2000.climbinggear.server.TestDatabase
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode

class HealthSpec :
    FunSpec({
        test("the probes answer without a login") {
            withServer {
                client.get("/healthz").status shouldBe HttpStatusCode.OK
                client.get("/readyz").status shouldBe HttpStatusCode.OK
            }
        }

        test("without the database the server is alive but not ready") {
            val database = GearDatabase.open(TestDatabase.create("unreachable"))
            withServer(database = { database }) {
                client.get("/readyz").status shouldBe HttpStatusCode.OK
                database.close()

                client.get("/healthz").status shouldBe HttpStatusCode.OK
                client.get("/readyz").status shouldBe HttpStatusCode.ServiceUnavailable
            }
        }
    })

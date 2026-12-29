package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.records
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class MaterialSyncSpec :
    FunSpec({
        test("a new user gets the default materials") {
            withServer {
                val materials = newUser().pull().changes.records(Material.ENTITY, Material.serializer())

                materials.sortedBy { it.sortOrder }.map { it.name } shouldContainExactly
                    listOf("Polyamide (nylon)", "Dyneema/UHMWPE", "Aluminium", "Steel", "EPS/Polycarbonate")
                materials.single { it.name == "Steel" }.maxLifetimeFromManufactureDays shouldBe null
            }
        }
    })

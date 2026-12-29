package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.core.GearJson
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

class StorableValuesSpec :
    FunSpec({
        context("texts are checked everywhere in a record") {
            withData(
                """{"notes": "Größe 🧗", "answers": [{"valueText": null, "valueNumber": 1.5}]}""" to true,
                """{"notes": "a\u0000b"}""" to false,
                """{"attributes": {"\u0000": "x"}}""" to false,
                """{"answers": [{"valueText": "half a pair \ud83e"}]}""" to false,
                """{"notes": "wrong order \udd57\ud83e"}""" to false,
                """{"notes": "\ud83e\udd57"}""" to true,
            ) { (json, storable) ->
                GearJson.parseToJsonElement(json).hasStorableTexts() shouldBe storable
            }
        }
    })

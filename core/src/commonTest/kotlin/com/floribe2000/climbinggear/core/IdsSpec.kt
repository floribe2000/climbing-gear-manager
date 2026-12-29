package com.floribe2000.climbinggear.core

import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class IdsSpec :
    FunSpec({
        test("new ids are valid and differ") {
            val id = Ids.new()

            Ids.isValid(id) shouldBe true
            Ids.new() shouldNotBe id
        }

        context("other spellings are not valid") {
            withData(
                nameFn = { "'$it'" },
                "",
                "A12",
                "123e4567e89b12d3a456426614174000",
                "123E4567-E89B-12D3-A456-426614174000",
                " 123e4567-e89b-12d3-a456-426614174000",
            ) { id -> Ids.isValid(id) shouldBe false }
        }
    })

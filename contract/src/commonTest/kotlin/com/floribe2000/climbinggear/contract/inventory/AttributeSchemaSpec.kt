package com.floribe2000.climbinggear.contract.inventory

import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.shouldBe

class AttributeSchemaSpec :
    FunSpec({
        fun invalid(
            category: Category,
            vararg attributes: Pair<String, String>,
        ) = AttributeSchema.invalidKeys(category, attributes.toMap())

        context("rope length") {
            withData("1", "60", "60.5", "500") { invalid(Category.ROPE, "rope.lengthM" to it) shouldBe emptySet() }

            withData(nameFn = { "'$it'" }, "", "0", "501", "60,5", "-60", " 60", "1e2", "NaN", "60m") {
                invalid(Category.ROPE, "rope.lengthM" to it) shouldBe setOf("rope.lengthM")
            }
        }

        test("a gate type has to be one of the choices") {
            invalid(Category.CARABINER, "carabiner.gateType" to "SCREW") shouldBe emptySet()
            invalid(Category.CARABINER, "carabiner.gateType" to "BALL_LOCK") shouldBe emptySet()
            invalid(Category.CARABINER, "carabiner.gateType" to "screw") shouldBe setOf("carabiner.gateType")
        }

        test("unknown attributes are accepted, because a newer version may have added them") {
            invalid(Category.ROPE, "rope.color" to "red", "carabiner.gateType" to "?") shouldBe emptySet()
        }

        test("keys are unique across all categories") {
            Category.entries
                .flatMap(AttributeSchema::forCategory)
                .map { it.key }
                .shouldBeUnique()
        }
    })

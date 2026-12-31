package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.client.material
import com.floribe2000.climbinggear.contract.gearconfig.Material
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class ConfigListSpec :
    FunSpec({
        fun entry(
            id: String,
            sortOrder: Int,
        ) = material(id = id).copy(sortOrder = sortOrder)

        fun List<Material>.move(
            index: Int,
            distance: Int,
        ) = moved(index, distance) { material, order -> material.copy(sortOrder = order) }
            .map { it.id to it.sortOrder }

        val ordered = listOf(entry("a", 10), entry("b", 20), entry("c", 30))

        test("moving an entry changes only the positions that are different afterwards") {
            ordered.move(index = 2, distance = -1) shouldContainExactly listOf("c" to 20, "b" to 30)
            ordered.move(index = 0, distance = -1).shouldBeEmpty()
            ordered.move(index = 2, distance = 1).shouldBeEmpty()
        }

        test("entries with the same position get different ones") {
            listOf(entry("a", 0), entry("b", 0)).move(index = 1, distance = -1) shouldContainExactly
                listOf("b" to 10, "a" to 20)
        }

        test("something new comes last") {
            ordered.nextSortOrder() shouldBe 40
            emptyList<Material>().nextSortOrder() shouldBe 10
        }
    })

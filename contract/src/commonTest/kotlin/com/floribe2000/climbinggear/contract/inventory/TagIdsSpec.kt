package com.floribe2000.climbinggear.contract.inventory

import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlin.math.sign

class TagIdsSpec :
    FunSpec({
        // Few characters, so that numbers, leading zeros and equal prefixes are common.
        val tagIds = Arb.list(Arb.element("0", "1", "2", "10", "A", "B", "-", " "), 0..5).map { it.joinToString("") }

        context("normalise") {
            withData(
                " a12 " to "A12",
                "a \t 12" to "A 12",
                "a\u00A012" to "A 12",
                "042" to "042",
                "  " to "",
            ) { (raw, expected) -> TagIds.normalise(raw) shouldBe expected }

            test("changes nothing the second time") {
                checkAll(Arb.string()) { raw ->
                    val once = TagIds.normalise(raw)
                    TagIds.normalise(once) shouldBe once
                }
            }
        }

        context("sequence") {
            withData(
                "a9" to listOf("A9", "A10", "A11"),
                "Q01" to listOf("Q01", "Q02", "Q03"),
                "099" to listOf("099", "100", "101"),
                "R2 12-B" to listOf("R2 12-B", "R2 13-B", "R2 14-B"),
                "9".repeat(30) to listOf("9".repeat(30), "1" + "0".repeat(30), "1" + "0".repeat(29) + "1"),
                "ROPE" to null,
                "" to null,
            ) { (first, expected) -> TagIds.sequence(first, count = 3) shouldBe expected }

            test("counts up in natural order without repeating an id") {
                checkAll(tagIds) { first ->
                    val ids = TagIds.sequence(first, count = 30).orEmpty()
                    ids.distinct() shouldBe ids
                    ids.sortedWith(TagIds.naturalOrder) shouldBe ids
                }
            }
        }

        context("natural order") {
            test("compares numbers by value") {
                listOf("B1", "A10", "A2", "A", "10", "9", "A2B", "A02").sortedWith(TagIds.naturalOrder) shouldBe
                    listOf("9", "10", "A", "A02", "A2", "A2B", "A10", "B1")
            }

            test("handles numbers longer than any integer type") {
                val long = "9".repeat(40)

                listOf("A1$long", "A$long").sortedWith(TagIds.naturalOrder) shouldBe listOf("A$long", "A1$long")
            }

            test("is a total order in which only identical ids are equal") {
                checkAll(tagIds, tagIds, tagIds) { a, b, c ->
                    val order = TagIds.naturalOrder
                    order.compare(a, b).sign shouldBe -order.compare(b, a).sign
                    (order.compare(a, b) == 0) shouldBe (a == b)
                    if (order.compare(a, b) <= 0 && order.compare(b, c) <= 0) {
                        (order.compare(a, c) <= 0) shouldBe true
                    }
                }
            }
        }

        context("candidates from text recognition") {
            val known = setOf("A12", "A2", "B10", "S5", "KIT-7", "042")

            withData(
                nameFn = { (lines, _) -> lines.toString() },
                listOf("a12") to listOf("A12"),
                listOf("Petzl A12 22kN") to listOf("A12"),
                listOf("A 12") to listOf("A12"),
                listOf("AI2") to listOf("A12"),
                listOf("B1O") to listOf("B10"),
                listOf("O42") to listOf("042"),
                listOf("kit 7") to listOf("KIT-7"),
                listOf("A2", "A12") to listOf("A2", "A12"),
                listOf("A123") to emptyList(),
                listOf("") to emptyList(),
            ) { (lines, expected) -> TagIds.candidatesFromOcr(lines, known) shouldContainExactly expected }

            test("exact matches come before lookalikes") {
                TagIds.candidatesFromOcr(listOf("S1"), setOf("51", "S1")) shouldContainExactly listOf("S1", "51")
            }

            test("every known id is found when it is read correctly") {
                checkAll(tagIds.map(TagIds::normalise)) { id ->
                    val expected = if (id.any { it.isLetterOrDigit() }) listOf(id) else emptyList()
                    TagIds.candidatesFromOcr(listOf(id), setOf(id)) shouldBe expected
                }
            }
        }
    })

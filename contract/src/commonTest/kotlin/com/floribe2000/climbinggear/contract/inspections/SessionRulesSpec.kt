package com.floribe2000.climbinggear.contract.inspections

import com.floribe2000.climbinggear.contract.timestamp
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class SessionRulesSpec :
    FunSpec({
        val item = Ids.new()
        val session =
            InspectionSession(
                id = Ids.new(),
                owner = OwnerRef.user(Ids.new()),
                title = "Annual check",
                startedAt = timestamp,
                itemIds = listOf(item),
                createdAt = timestamp,
                updatedAt = timestamp,
            )

        test("a normal session has no problems") {
            SessionRules.problems(session) shouldBe emptySet()
        }

        listOf(
            session.copy(id = "annual") to SessionProblem.INVALID_ID,
            session.copy(title = " ") to SessionProblem.TITLE_MISSING,
            session.copy(title = "x".repeat(201)) to SessionProblem.TEXT_TOO_LONG,
            session.copy(notes = "x".repeat(10_001)) to SessionProblem.TEXT_TOO_LONG,
            session.copy(itemIds = emptyList()) to SessionProblem.NO_ITEMS,
            session.copy(itemIds = List(1001) { Ids.new() }) to SessionProblem.TOO_MANY_ITEMS,
            session.copy(itemIds = listOf(item, item)) to SessionProblem.INVALID_ITEMS,
            session.copy(itemIds = listOf("A12")) to SessionProblem.INVALID_ITEMS,
        ).forEachIndexed { index, (invalid, problem) ->
            test("problem ${index + 1}: $problem") {
                SessionRules.problems(invalid) shouldBe setOf(problem)
            }
        }
    })

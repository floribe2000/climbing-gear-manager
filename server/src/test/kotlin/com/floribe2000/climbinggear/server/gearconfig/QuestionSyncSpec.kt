package com.floribe2000.climbinggear.server.gearconfig

import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionList
import com.floribe2000.climbinggear.contract.gearconfig.QuestionRules
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.server.TestDatabase
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.newAdmin
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.records
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.shouldBe
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.time.Instant

/** Has a database of its own, because questions are the same for everybody. */
class QuestionSyncSpec :
    FunSpec({
        val database = GearDatabase.open(TestDatabase.create("questions"))
        afterSpec { database.close() }

        fun newQuestion() =
            ChecklistQuestion(
                id = Ids.new(),
                category = Category.ROPE,
                text = LocalizedText("How deep are the cuts?", "Wie tief sind die Schnitte?"),
                helpText = LocalizedText("Check both ends", "Prüfe beide Enden"),
                type = QuestionType.CHOICE,
                choices =
                    listOf(
                        QuestionChoice(LocalizedText("none", "keine")),
                        QuestionChoice(LocalizedText("no sheath", "kein Mantel"), remembered = true),
                        QuestionChoice(LocalizedText("deep", "tief"), fails = true),
                    ),
                sortOrder = 100,
                updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
            )

        test("there are valid first questions for every category") {
            withServer {
                val questions = newUser().questions()

                questions.filter { QuestionRules.problems(it).isNotEmpty() }.shouldBeEmpty()
                val byCategory = questions.groupBy { it.category }
                byCategory.keys shouldContainExactlyInAnyOrder Category.selectable
                byCategory.values.forEach { ofCategory ->
                    ofCategory.size shouldBeInRange 5..8
                    ofCategory.map { it.sortOrder }.distinct().size shouldBe ofCategory.size
                    ofCategory.any { it.failAnswer != null || it.choices.any(QuestionChoice::fails) } shouldBe true
                }
            }
        }

        test("only what an item does not have is remembered at first") {
            withServer {
                val choices = newUser().questions().flatMap { it.choices }

                val remembered = choices.filter { it.remembered }
                remembered.shouldNotBeEmpty()
                remembered shouldContainExactly choices.filter { it.text.en.startsWith("It has no ") }
                remembered.none { it.fails } shouldBe true
            }
        }

        test("a new question reaches everybody, and a changed one replaces it") {
            withServer(database = { database }) {
                val (admin, anna) = newAdmin() to newUser()
                val question = newQuestion()

                val response = admin.saveQuestions(question)
                val stored = anna.questions().single { it.id == question.id }
                stored shouldBe question.copy(updatedAt = stored.updatedAt)
                GearJson.decodeFromString<QuestionList>(response.bodyAsText()).questions shouldContainExactly
                    listOf(stored)

                val changed =
                    stored.copy(
                        type = QuestionType.YES_NO,
                        helpText = null,
                        choices = emptyList(),
                        failAnswer = true,
                        archived = true,
                    )
                val before = anna.pull().next
                admin.saveQuestions(changed, *anna.questions().filter { it.id != question.id }.toTypedArray())
                val pulled =
                    anna
                        .pull(since = before)
                        .changes
                        .records(ChecklistQuestion.ENTITY, ChecklistQuestion.serializer())
                        .single()
                pulled shouldBe changed.copy(updatedAt = pulled.updatedAt)
            }
        }

        test("if one question is not valid, none is saved") {
            withServer(database = { database }) {
                val admin = newAdmin()
                val before = admin.pull().next

                listOf(
                    newQuestion().copy(choices = emptyList()),
                    newQuestion().copy(text = LocalizedText("a\u0000b", "c")),
                    newQuestion().copy(id = "cuts"),
                ).forEach { invalid ->
                    admin.saveQuestions(newQuestion(), invalid).status shouldBe HttpStatusCode.BadRequest
                }

                admin.pull(since = before).changes.shouldBeEmpty()
            }
        }

        test("only admins change questions") {
            withServer(database = { database }) {
                val anna = newUser()
                val question = anna.questions().first()

                anna.saveQuestions(question.copy(archived = true)).status shouldBe HttpStatusCode.Forbidden

                anna.questions() shouldContain question
            }
        }
    })

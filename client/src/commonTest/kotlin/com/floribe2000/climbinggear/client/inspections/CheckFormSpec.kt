package com.floribe2000.climbinggear.client.inspections

import com.floribe2000.climbinggear.client.gearItem
import com.floribe2000.climbinggear.client.gearPart
import com.floribe2000.climbinggear.client.inspection
import com.floribe2000.climbinggear.client.question
import com.floribe2000.climbinggear.client.testDay
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import com.floribe2000.climbinggear.contract.inspections.InspectionAnswer
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class CheckFormSpec :
    FunSpec({
        val gate = question("q1")
        val wear =
            question("q2", "How worn is it?").copy(
                type = QuestionType.CHOICE,
                failAnswer = null,
                choices =
                    listOf(
                        QuestionChoice(LocalizedText("Hardly", "Kaum")),
                        QuestionChoice(LocalizedText("Sharp edges", "Scharfe Kanten"), fails = true),
                    ),
            )
        val depth = question("q3", "How deep are the grooves?").copy(type = QuestionType.NUMBER, failAnswer = null)
        val remark = question("q4", "Anything else?").copy(type = QuestionType.TEXT, failAnswer = null)
        val item = gearItem("i1")
        val empty = Check(item, listOf(gate, wear, depth, remark).map { AskedQuestion(it) }, CheckForm())

        fun Check.with(form: CheckForm) = copy(form = form)

        test("nothing is entered at first, and only questions with given answers are missed") {
            empty.unanswered shouldBe 2
            // The history has to show what was forgotten.
            empty.answers.map { it.questionId to it.hasValue } shouldContainExactly listOf("q1" to false, "q2" to false)
            empty.doubts shouldContainExactly listOf(Doubt.UNANSWERED)
            empty.outcome shouldBe InspectionOutcome.PASS
            empty.condition shouldBe Condition.GOOD
        }

        test("every answer keeps the question and its value") {
            val check =
                empty
                    .with(empty.answer("q1", AnswerForm(yes = true)))
                    .run { with(answer("q2", AnswerForm(choice = "Hardly"))) }
                    .run { with(answer("q3", AnswerForm(text = " 0,5 "))) }
                    .run { with(answer("q4", AnswerForm(text = " Fine "))) }

            check.answers.map {
                listOf(
                    it.valueBool,
                    it.valueChoice,
                    it.valueNumber,
                    it.valueText,
                )
            } shouldContainExactly
                listOf(
                    listOf(true, null, null, null),
                    listOf(null, "Hardly", null, null),
                    listOf(null, null, 0.5, null),
                    listOf(null, null, null, "Fine"),
                )
            check.answers.map { it.questionTextSnapshot } shouldContainExactly
                listOf(gate, wear, depth, remark).map { it.text.en }
            check.unanswered shouldBe 0
            check.failing.shouldBeEmpty()
            check.result(testDay)?.answers shouldBe check.answers
        }

        test("a failing answer suggests that the item is damaged") {
            for (failing in listOf(
                empty.answer("q1", AnswerForm(yes = false)),
                empty.answer("q2", AnswerForm(choice = "Sharp edges")),
            )) {
                val check = empty.with(failing)
                check.outcome shouldBe InspectionOutcome.FAIL
                check.condition shouldBe Condition.DAMAGED
                check.failing.size shouldBe 1
                check.answers.single { it.hasValue }.failed shouldBe true
            }
        }

        test("the user can decide otherwise, until another answer changes the suggestion") {
            val worn = empty.with(CheckForm(chosenOutcome = InspectionOutcome.PASS_WITH_WEAR))
            worn.condition shouldBe Condition.WORN

            worn.with(worn.answer("q1", AnswerForm(yes = true))).outcome shouldBe InspectionOutcome.PASS_WITH_WEAR
            val failed = worn.with(worn.answer("q1", AnswerForm(yes = false)))
            failed.outcome shouldBe InspectionOutcome.FAIL

            val passed = failed.with(failed.form.copy(chosenOutcome = InspectionOutcome.PASS))
            passed.outcome shouldBe InspectionOutcome.PASS
            passed.with(passed.answer("q2", AnswerForm(choice = "Sharp edges"))).outcome shouldBe InspectionOutcome.FAIL
        }

        test("a worse outcome than the suggested one is never dropped") {
            for (chosen in listOf(InspectionOutcome.FAIL, InspectionOutcome.RETIRE)) {
                val check = empty.with(CheckForm(chosenOutcome = chosen))
                val failing = check.with(check.answer("q1", AnswerForm(yes = false)))
                failing.outcome shouldBe chosen
                failing.with(failing.answer("q1", AnswerForm(yes = true))).outcome shouldBe chosen
            }
        }

        test("the user has to confirm that something passes that was damaged or has a problem") {
            val answered = CheckForm(mapOf("q1" to AnswerForm(yes = false), "q2" to AnswerForm(choice = "Hardly")))
            val damaged = Check(item.copy(condition = Condition.DAMAGED), empty.questions, answered)
            damaged.doubts.shouldBeEmpty()
            damaged.with(answered.copy(chosenOutcome = InspectionOutcome.PASS)).doubts shouldContainExactly
                listOf(Doubt.PASSES_WITH_PROBLEM, Doubt.WAS_DAMAGED)
            Check(item, emptyList(), CheckForm()).doubts shouldContainExactly listOf(Doubt.NO_QUESTIONS)
        }

        test("text that is not a number has to be corrected") {
            for (text in listOf("two", "1e5", "NaN", "1.2.3")) {
                val check = empty.with(empty.answer("q3", AnswerForm(text = text)))
                check.invalid shouldBe setOf("q3")
                check.result(testDay).shouldBeNull()
            }
            empty.with(empty.answer("q3", AnswerForm(text = " "))).invalid.shouldBeEmpty()
        }

        test("without a known condition the user has to choose one") {
            val check = empty.copy(item = item.copy(condition = Condition.UNKNOWN))
            check.result(testDay).shouldBeNull()
            check.with(CheckForm(chosenCondition = Condition.GOOD)).result(testDay)?.resultingCondition shouldBe
                Condition.GOOD
        }

        test("the date is today unless another one is picked") {
            empty.result(testDay)?.date shouldBe testDay
        }

        test("what was chosen for an identical item can be taken over, also from a device with another language") {
            val others =
                listOf(
                    InspectionAnswer("q1", "", valueBool = true),
                    InspectionAnswer("q2", "", valueChoice = "Kaum"),
                    InspectionAnswer("q3", "", valueNumber = 2.0),
                    InspectionAnswer("gone", "", valueBool = false),
                )
            empty.with(empty.answerLike(item, others)).form.answers shouldBe
                mapOf(
                    "q1" to AnswerForm(yes = true),
                    "q2" to AnswerForm(choice = "Hardly"),
                )
            // An answer that is not offered any more.
            empty.answerLike(item, listOf(InspectionAnswer("q2", "", valueChoice = "Rusty"))).answers shouldBe
                emptyMap()
        }

        test("the next check starts with what the item did not have, and the user can change it") {
            val lock =
                question("q5", "Does the lock work?").copy(
                    type = QuestionType.CHOICE,
                    failAnswer = null,
                    choices =
                        listOf(
                            QuestionChoice(LocalizedText("Yes", "Ja")),
                            QuestionChoice(
                                LocalizedText("It has no lock", "Er hat keine Verriegelung"),
                                remembered = true,
                            ),
                        ),
                )
            val questions = listOf(lock, wear).map { AskedQuestion(it) }

            fun earlier(vararg answers: InspectionAnswer) = inspection("n", "i1").copy(answers = answers.toList())
            val withoutLock =
                earlier(
                    InspectionAnswer("q5", "", valueChoice = "Er hat keine Verriegelung"),
                    InspectionAnswer("q2", "", valueChoice = "Hardly"),
                )
            val remembered = rememberedAnswers(questions, listOf(earlier(), withoutLock))
            remembered shouldBe mapOf("q5" to AnswerForm(choice = "It has no lock"))

            val check = Check(item, questions, CheckForm(), remembered)
            check.unanswered shouldBe 1
            check.answers.first().valueChoice shouldBe "It has no lock"
            val changed = check.with(check.answer("q5", AnswerForm(choice = "Yes")))
            changed.answers.first().valueChoice shouldBe "Yes"
            check.with(check.answer("q5", AnswerForm())).unanswered shouldBe 2

            // An identical item says nothing about what is known of this one.
            val likeOther =
                check.answerLike(
                    item,
                    listOf(
                        InspectionAnswer("q5", "", valueChoice = "Yes"),
                        InspectionAnswer("q2", "", valueChoice = "Hardly"),
                    ),
                )
            check.with(likeOther).answers.map { it.valueChoice } shouldContainExactly listOf("It has no lock", "Hardly")

            // A wrong answer does not come back after it was corrected or taken back.
            for (corrected in listOf("Yes", null)) {
                val last = earlier(InspectionAnswer("q5", "", valueChoice = corrected))
                rememberedAnswers(questions, listOf(last, withoutLock)) shouldBe emptyMap()
            }
            // A reworded answer has to be chosen again.
            val reworded = lock.copy(choices = lock.choices.map { it.copy(text = LocalizedText("None", "Keine")) })
            rememberedAnswers(listOf(AskedQuestion(reworded)), listOf(withoutLock)) shouldBe emptyMap()
        }

        context("parts") {
            val cuts = question("q6", "Is it free of cuts?", Category.SLING)
            val (long, short) = gearPart("Long sling") to gearPart("Short sling")
            val device = item.copy(parts = listOf(long, short))
            val questions = listOf(gate, cuts, cuts.copy(id = "q7", archived = true))
            val check = Check(device, questions.about(device), CheckForm())

            fun AskedQuestion.id() = question.id to part?.name

            test("every part is asked about, also if two parts have the same questions") {
                check.questions.map { it.id() } shouldContainExactly
                    listOf("q1" to null, "q6" to "Long sling", "q6" to "Short sling")
                check.unanswered shouldBe 3
            }

            test("one failing part fails the item, and its answer names the part") {
                val form = check.answer(check.questions.last().key, AnswerForm(yes = false))

                val answered = check.with(form)
                answered.outcome shouldBe InspectionOutcome.FAIL
                answered.unanswered shouldBe 2
                answered.answers.single { it.failed }.run { partId to partNameSnapshot } shouldBe
                    (short.id to "Short sling")
            }

            test("another item gets the answers only if it has the same parts, in any order") {
                val answers =
                    check
                        .with(check.answer(check.questions.last().key, AnswerForm(yes = false)))
                        .answers
                val same = item.copy(parts = listOf(gearPart("short SLING"), gearPart("Long sling")))
                val fresh = Check(same, questions.about(same), CheckForm())

                fresh
                    .with(fresh.answerLike(device, answers))
                    .answers
                    .single { it.failed }
                    .partId shouldBe
                    same.parts.first().id
                same.partsLike(item).shouldBeNull()
                item.partsLike(item) shouldBe emptyMap()
            }

            test("answers are remembered for each part until it is replaced") {
                val none = QuestionChoice(LocalizedText("It has no label", "Kein Etikett"), remembered = true)
                val label =
                    cuts.copy(type = QuestionType.CHOICE, failAnswer = null, choices = listOf(none, none))
                val answer = InspectionAnswer("q6", "", valueChoice = "Kein Etikett", partId = long.id)
                val earlier = listOf(inspection("n", "i1").copy(answers = listOf(answer)))

                rememberedAnswers(listOf(label).about(device), earlier).keys shouldBe
                    setOf(AskedQuestion(label, long).key)
                val replaced = device.copy(parts = listOf(long.copy(id = "new"), short))
                rememberedAnswers(listOf(label).about(replaced), earlier) shouldBe emptyMap()
            }
        }
    })

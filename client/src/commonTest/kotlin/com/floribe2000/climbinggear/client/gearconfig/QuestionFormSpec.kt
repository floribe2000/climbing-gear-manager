package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.client.question
import com.floribe2000.climbinggear.contract.gearconfig.LocalizedText
import com.floribe2000.climbinggear.contract.gearconfig.QuestionChoice
import com.floribe2000.climbinggear.contract.gearconfig.QuestionType
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class QuestionFormSpec :
    FunSpec({
        val text = TextForm("Any cuts?", "Schnitte?")
        val none = ChoiceForm(TextForm("none ", " keine"))
        val deep = ChoiceForm(TextForm("deep", "tief"), fails = true)
        val choice = QuestionForm(text = text, type = QuestionType.CHOICE, choices = listOf(none, deep))

        test("only what was edited changes, because another admin may have changed the rest") {
            val stored = question()
            val current = stored.copy(failAnswer = true, archived = true, helpText = LocalizedText("Look", "Sieh"))

            stored.toForm().copy(text = text).applyTo(current, stored.toForm()) shouldBe
                current.copy(text = LocalizedText("Any cuts?", "Schnitte?"))
        }

        test("another kind of answer replaces everything that belongs to the old one") {
            val initial = question().toForm()
            val choices =
                listOf(
                    QuestionChoice(LocalizedText("none", "keine")),
                    QuestionChoice(LocalizedText("deep", "tief"), fails = true),
                )
            val changed = choice.copy(text = initial.text, failAnswer = initial.failAnswer).applyTo(question(), initial)

            changed shouldBe question().copy(type = QuestionType.CHOICE, failAnswer = null, choices = choices)
            changed.toForm().copy(type = QuestionType.TEXT).applyTo(changed, changed.toForm()) shouldBe
                question().copy(type = QuestionType.TEXT, failAnswer = null)
        }

        test("editing an answer keeps what the admin has set for it") {
            val lock = ChoiceForm(TextForm("It has no lock", "Er hat keine Verriegelung"), remembered = true)
            val stored = choice.copy(choices = listOf(none, lock)).applyTo(question(), question().toForm())
            val renamed = lock.copy(text = TextForm("No lock", "Keine Verriegelung"))

            stored
                .toForm()
                .copy(choices = listOf(none, renamed))
                .applyTo(stored, stored.toForm())
                .choices shouldContainExactly
                listOf(
                    QuestionChoice(LocalizedText("none", "keine")),
                    QuestionChoice(LocalizedText("No lock", "Keine Verriegelung"), remembered = true),
                )
        }

        test("the help can be removed again") {
            val stored = question().copy(helpText = LocalizedText("Look", "Sieh"))

            stored
                .toForm()
                .copy(help = TextForm(" ", ""))
                .applyTo(stored, stored.toForm())
                .helpText shouldBe null
        }

        test("the question is needed in both languages, the help in both or none") {
            QuestionForm(text = text).errors.shouldBeEmpty()
            QuestionForm(text = text, help = text).errors.shouldBeEmpty()
            QuestionForm().errors shouldContainExactly setOf(QuestionFormError.TEXT_EN, QuestionFormError.TEXT_DE)
            QuestionForm(text = text, help = TextForm(de = "Sieh genau hin")).errors shouldContainExactly
                setOf(QuestionFormError.HELP_EN)
        }

        test("a choice needs at least two different answers") {
            choice.errors.shouldBeEmpty()
            choice.copy(choices = listOf(none)).errors shouldContainExactly setOf(QuestionFormError.CHOICES_TOO_FEW)
            choice.copy(choices = listOf(none, ChoiceForm())).errors shouldContainExactly
                setOf(QuestionFormError.CHOICE_EMPTY)
            choice.copy(choices = listOf(none, deep.copy(text = TextForm("deep", "keine")))).errors shouldContainExactly
                setOf(QuestionFormError.CHOICES_EQUAL)
            // Not visible, so it does not matter.
            choice.copy(type = QuestionType.TEXT, choices = emptyList()).errors.shouldBeEmpty()
        }
    })

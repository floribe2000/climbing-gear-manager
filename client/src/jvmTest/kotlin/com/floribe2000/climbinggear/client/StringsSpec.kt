package com.floribe2000.climbinggear.client

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.io.File

class StringsSpec :
    FunSpec({
        fun content(directory: String) = File("src/commonMain/composeResources/$directory/strings.xml").readText()

        /** The quantities of all texts with a number, with their placeholders. */
        fun plurals(directory: String): Map<String, List<String>> =
            Regex("""<plurals name="(\w+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
                .findAll(content(directory))
                .associate { match ->
                    val (name, items) = match.destructured
                    name to
                        Regex("""quantity="(\w+)">.*?(%\d\$\w)""")
                            .findAll(items)
                            .map { it.groupValues.drop(1).joinToString(" ") }
                            .toList()
                }

        /** The names of all texts with their placeholders. */
        fun texts(directory: String): Map<String, List<String>> =
            Regex("""<string name="(\w+)">(.*?)</string>""")
                .findAll(content(directory))
                .associate { match ->
                    val (name, text) = match.destructured
                    name to
                        Regex("""%\d\$\w""")
                            .findAll(text)
                            .map { it.value }
                            .sorted()
                            .toList()
                }

        test("every text exists in English and German with the same placeholders") {
            texts("values-de") shouldBe texts("values")
            plurals("values-de") shouldBe plurals("values")
        }
    })

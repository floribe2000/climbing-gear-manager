package com.floribe2000.climbinggear.client

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.io.File

class StringsSpec :
    FunSpec({
        /** The names of all texts with their placeholders. */
        fun texts(directory: String): Map<String, List<String>> =
            Regex("""<string name="(\w+)">(.*?)</string>""")
                .findAll(File("src/commonMain/composeResources/$directory/strings.xml").readText())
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
        }
    })

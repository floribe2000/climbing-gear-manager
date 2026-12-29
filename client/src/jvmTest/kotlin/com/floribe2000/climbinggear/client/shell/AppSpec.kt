package com.floribe2000.climbinggear.client.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import io.kotest.core.spec.style.FunSpec

@OptIn(ExperimentalTestApi::class)
class AppSpec :
    FunSpec({
        test("the app shows data from the database") {
            val database = openDatabase()

            runComposeUiTest {
                setContent { App(database) }

                waitUntilExactlyOneExists(hasText("0", substring = true), timeoutMillis = 5_000)
            }
            database.close()
        }
    })

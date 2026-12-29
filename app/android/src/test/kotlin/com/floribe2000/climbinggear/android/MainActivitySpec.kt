package com.floribe2000.climbinggear.android

import androidx.activity.ComponentActivity
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class MainActivitySpec :
    FunSpec({
        test("the launcher activity can host Compose") {
            ComponentActivity::class.java.isAssignableFrom(MainActivity::class.java) shouldBe true
        }
    })

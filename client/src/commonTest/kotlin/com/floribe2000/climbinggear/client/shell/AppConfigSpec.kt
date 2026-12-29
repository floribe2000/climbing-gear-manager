package com.floribe2000.climbinggear.client.shell

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class AppConfigSpec :
    FunSpec({
        test("the web app finds the login server next to its own address") {
            AppConfig.ofWebApp("https://gear.example.org") shouldBe
                AppConfig("https://gear.example.org", "https://auth.example.org/realms/gear")
        }
    })

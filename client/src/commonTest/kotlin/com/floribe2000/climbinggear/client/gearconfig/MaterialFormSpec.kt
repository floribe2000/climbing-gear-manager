package com.floribe2000.climbinggear.client.gearconfig

import com.floribe2000.climbinggear.client.material
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class MaterialFormSpec :
    FunSpec({
        val steel = material(name = "Steel").copy(checkIntervalDays = 365, maxLifetimeFromManufactureDays = 3652)

        test("only what was edited changes, because another admin may have changed the rest") {
            val initial = steel.toForm()
            val edited = initial.copy(checkInterval = " 180 ", lifetime = "", description = " Ice screws ")
            val current = steel.copy(name = "Carbon steel", archived = true)

            edited.applyTo(current, initial) shouldBe
                current.copy(
                    checkIntervalDays = 180,
                    maxLifetimeFromManufactureDays = null,
                    description = "Ice screws",
                )
        }

        test("a name and an interval are required, the other numbers are optional") {
            MaterialForm(name = "Steel").errors.shouldBeEmpty()
            MaterialForm(name = " ", checkInterval = "").errors shouldContainExactly
                setOf(MaterialFormError.NAME_MISSING, MaterialFormError.CHECK_INTERVAL)
        }

        test("numbers have to be possible") {
            MaterialForm(
                name = "Steel",
                checkInterval = "0",
                wornCheckInterval = "ten",
                lifetime = "36501",
                lifetimeFromFirstUse = "-1",
            ).errors shouldContainExactly
                setOf(
                    MaterialFormError.CHECK_INTERVAL,
                    MaterialFormError.WORN_CHECK_INTERVAL,
                    MaterialFormError.LIFETIME,
                    MaterialFormError.LIFETIME_FROM_FIRST_USE,
                )
        }
    })

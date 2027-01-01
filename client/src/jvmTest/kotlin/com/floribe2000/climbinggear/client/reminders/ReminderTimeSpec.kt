package com.floribe2000.climbinggear.client.reminders

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.datetime.TimeZoneContext
import kotlin.time.Instant

/** Not in the browser, which does not know any time zone by name. Nothing is planned there. */
class ReminderTimeSpec :
    FunSpec({
        test("the next run is at 9 in the morning, also when the clocks change") {
            val zone = TimeZoneContext.System.get("Europe/Berlin")

            fun next(now: String) = nextReminderTime(Instant.parse(now), zone).toString()
            next("2026-06-15T05:00:00Z") shouldBe "2026-06-15T07:00:00Z"
            next("2026-06-15T07:00:00Z") shouldBe "2026-06-16T07:00:00Z"
            next("2026-06-15T21:59:00Z") shouldBe "2026-06-16T07:00:00Z"
            next("2026-10-24T07:00:05Z") shouldBe "2026-10-25T08:00:00Z"
        }
    })

package com.floribe2000.climbinggear.client.core.ui

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** In the user's language, for example "29 Dec 2026". */
expect fun formatDate(date: LocalDate): String

/** In the user's language. */
expect fun formatDateTime(dateTime: LocalDateTime): String

fun formatInstant(instant: Instant): String =
    formatDateTime(instant.toLocalDateTime(TimeZoneContext.System.currentTimeZone()))

/** The current date on this device. */
class Today(
    private val clock: Clock = Clock.System,
) {
    val value: LocalDate get() = clock.todayIn(TimeZoneContext.System.currentTimeZone())

    /** Emits the date and every later one, because the app can stay open for days. */
    fun updates(): Flow<LocalDate> =
        flow {
            while (true) {
                emit(value)
                delay(1.minutes)
            }
        }.distinctUntilChanged()
}

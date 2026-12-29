@file:OptIn(ExperimentalWasmJsInterop::class)

package com.floribe2000.climbinggear.client.core.ui

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.number
import kotlin.js.ExperimentalWasmJsInterop

actual fun formatDate(date: LocalDate): String = browserDate(date.year, date.month.number, date.day)

actual fun formatDateTime(dateTime: LocalDateTime): String =
    with(dateTime) { browserDateTime(year, month.number, day, hour, minute) }

private fun browserDate(
    year: Int,
    month: Int,
    day: Int,
): String = js("new Date(year, month - 1, day).toLocaleDateString(navigator.language, { dateStyle: 'medium' })")

private fun browserDateTime(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
): String =
    js(
        """new Date(year, month - 1, day, hour, minute)
            .toLocaleString(navigator.language, { dateStyle: 'medium', timeStyle: 'short' })""",
    )

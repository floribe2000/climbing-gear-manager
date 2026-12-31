package com.floribe2000.climbinggear.server.core.sync

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Instant

private val storableYears = 1..9999
private val storableInstants = Instant.parse("0001-01-01T00:00:00Z")..Instant.parse("9999-12-31T23:59:59Z")

/** Whether Postgres and every client can hold the date. Kotlin's range is much larger. */
val LocalDate.isStorable: Boolean get() = year in storableYears

internal val Instant.isStorable: Boolean get() = this in storableInstants

/** Whether Postgres can store all texts of this element. It has no NUL character and no halves of character pairs. */
internal fun JsonElement.hasStorableTexts(): Boolean =
    when (this) {
        is JsonObject -> all { (key, value) -> key.isStorable() && value.hasStorableTexts() }
        is JsonArray -> all { it.hasStorableTexts() }
        is JsonPrimitive -> !isString || content.isStorable()
    }

/** Whether Postgres can store this text. */
fun String.isStorable(): Boolean {
    var expectsLowSurrogate = false
    for (char in this) {
        if (char == '\u0000' || char.isLowSurrogate() != expectsLowSurrogate) return false
        expectsLowSurrogate = char.isHighSurrogate()
    }
    return !expectsLowSurrogate
}

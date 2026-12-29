package com.floribe2000.climbinggear.server.core.database

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.datetime.timestampWithTimeZone
import java.time.ZoneOffset
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

/** A `TIMESTAMPTZ`. Exposed's own `timestamp` would depend on the time zone of the server. */
fun Table.instant(name: String): Column<Instant> =
    timestampWithTimeZone(name).transform(
        wrap = { it.toInstant().toKotlinInstant() },
        unwrap = { it.toJavaInstant().atOffset(ZoneOffset.UTC) },
    )

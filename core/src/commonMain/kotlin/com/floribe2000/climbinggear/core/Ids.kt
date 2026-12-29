package com.floribe2000.climbinggear.core

import kotlin.uuid.Uuid

/** Record ids are UUID strings created by the client that creates the record, so offline creation never collides. */
object Ids {
    fun new(): String = Uuid.random().toString()

    /** Accepts only the canonical lower-case form, so that one record can never be addressed by two spellings. */
    fun isValid(id: String): Boolean = Uuid.parseHexDashOrNull(id)?.toString() == id
}

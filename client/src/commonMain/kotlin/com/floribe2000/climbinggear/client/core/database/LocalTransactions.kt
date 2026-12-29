package com.floribe2000.climbinggear.client.core.database

/**
 * Groups writes, so that a record and its outbox entry are always stored together or not at all.
 *
 * Calls may be nested: an inner transaction becomes part of the outer one.
 */
interface LocalTransactions {
    suspend fun <T> write(block: suspend () -> T): T
}

package com.floribe2000.climbinggear.client.core.database

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * Groups writes, so that a record and its outbox entry are always stored together or not at all.
 *
 * Calls may be nested: an inner transaction becomes part of the outer one.
 */
interface LocalTransactions {
    suspend fun <T> write(block: suspend () -> T): T
}

/**
 * Transactions that belong to the session of the user, not to the screen that started them.
 *
 * Leaving a screen cancels its coroutines, but must not undo what the user has just saved. When the session ends, its
 * scope waits for the running transactions, so that they never use a closed database.
 */
class SessionTransactions(
    private val database: LocalTransactions,
    private val scope: CoroutineScope,
) : LocalTransactions {
    private object InTransaction : AbstractCoroutineContextElement(Key), CoroutineContext.Element

    private object Key : CoroutineContext.Key<InTransaction>

    override suspend fun <T> write(block: suspend () -> T): T =
        if (currentCoroutineContext()[Key] != null) {
            database.write(block)
        } else {
            scope.async(InTransaction) { database.write(block) }.await()
        }
}

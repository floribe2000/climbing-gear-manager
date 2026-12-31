package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.AccessPolicy
import com.floribe2000.climbinggear.core.sync.Change
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.MutationResult
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.core.sync.OwnedRecord
import com.floribe2000.climbinggear.core.sync.RecordPatch
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.core.sync.SyncRecord
import com.floribe2000.climbinggear.server.core.logging.logger
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.sql.SQLException

/** Applies the mutations of one push, one after the other. A rejected one does not affect the others. */
internal class PushProcessor(
    private val handlers: Map<String, SyncHandler<*>>,
    private val write: SyncWrite,
    private val transaction: JdbcTransaction,
) {
    private val principal = write.principal

    fun process(mutation: Mutation): MutationResult {
        val handler = handlers[mutation.entity]
        return try {
            applyOnce(handler ?: reject(RejectionReason.UNKNOWN_ENTITY), mutation)
        } catch (e: RejectedException) {
            val current = handler?.let { currentState(it, mutation.recordId) }
            MutationResult(mutation.mutationId, MutationStatus.REJECTED, reason = e.reason, current = current)
        }
    }

    private fun applyOnce(
        handler: SyncHandler<*>,
        mutation: Mutation,
    ): MutationResult {
        if (!Ids.isValid(mutation.mutationId) || !Ids.isValid(mutation.recordId)) {
            reject(RejectionReason.INVALID_PAYLOAD)
        }
        val appliedAt = MutationsTable.appliedAt(principal.userId, mutation.mutationId)
        if (appliedAt != null) {
            write.recogniseEarlierPush(appliedAt)
            return MutationResult(mutation.mutationId, MutationStatus.ALREADY_APPLIED, appliedAt)
        }
        return undoneIfRejected {
            when (handler) {
                is OwnedSyncHandler<*> if mutation.op in handler.allowedOps -> apply(handler, mutation)

                // Global configuration, clubs and memberships are not changed by a push, and settings only in one way.
                else -> reject(RejectionReason.FORBIDDEN)
            }
        }
    }

    private fun <T : OwnedRecord> apply(
        handler: OwnedSyncHandler<T>,
        mutation: Mutation,
    ): MutationResult {
        val stored = handler.table.find(mutation.recordId)?.record
        if (mutation.op == MutationOp.CREATE) {
            if (stored != null) reject(RejectionReason.ALREADY_EXISTS)
            create(handler, mutation)
            return applied(mutation, MutationStatus.APPLIED)
        }

        if (stored != null && !AccessPolicy.canWrite(principal, stored.owner)) reject(RejectionReason.FORBIDDEN)
        if (stored == null || stored.deletedAt != null) {
            // Deleting something that is already gone is what the user wanted. There is nothing to remember either.
            if (mutation.op == MutationOp.DELETE) return MutationResult(mutation.mutationId, MutationStatus.APPLIED)
            reject(RejectionReason.NOT_FOUND)
        }

        val foreignChange = write.lastForeignChange(handler.entity, stored.id, stored.updatedAt)
        if (mutation.op == MutationOp.UPDATE) update(handler, stored, mutation) else delete(handler, stored)

        val base = mutation.baseUpdatedAt
        val overwroteNewer = base != null && foreignChange != null && foreignChange > base
        return applied(mutation, if (overwroteNewer) MutationStatus.OVERWROTE_NEWER else MutationStatus.APPLIED)
    }

    private fun applied(
        mutation: Mutation,
        status: MutationStatus,
    ): MutationResult {
        MutationsTable.add(principal.userId, mutation.mutationId, write.now)
        return MutationResult(mutation.mutationId, status, updatedAt = write.now)
    }

    private fun <T : OwnedRecord> create(
        handler: OwnedSyncHandler<T>,
        mutation: Mutation,
    ) {
        val stamp = write.stamp(handler.entity, mutation.recordId, previousUpdatedAt = null)
        val record = decode(handler, RecordPatch.create(handler.entity, mutation.payload, stamp.updatedAt))
        if (record.id != mutation.recordId) reject(RejectionReason.INVALID_PAYLOAD)
        if (!AccessPolicy.canWrite(principal, record.owner)) reject(RejectionReason.FORBIDDEN)
        check(handler, record, previous = null)
        handler.table.insert(StoredRecord(record, stamp.serverSeq))
        handler.afterWrite(write, record, previous = null)
    }

    private fun <T : OwnedRecord> update(
        handler: OwnedSyncHandler<T>,
        stored: T,
        mutation: Mutation,
    ) {
        val stamp = write.stamp(handler.entity, stored.id, stored.updatedAt)
        val changed = RecordPatch.apply(handler.entity, handler.encode(stored), mutation.payload)
        val record = decode(handler, JsonObject(changed + ("updatedAt" to JsonPrimitive(stamp.updatedAt.toString()))))
        check(handler, record, previous = stored)
        handler.table.update(StoredRecord(record, stamp.serverSeq))
        handler.afterWrite(write, record, previous = stored)
    }

    private fun <T : OwnedRecord> delete(
        handler: OwnedSyncHandler<T>,
        stored: T,
    ) {
        val stamp = write.stamp(handler.entity, stored.id, stored.updatedAt)
        val time = JsonPrimitive(stamp.updatedAt.toString())
        val deleted = JsonObject(handler.encode(stored) + mapOf("updatedAt" to time, "deletedAt" to time))
        val record = decode(handler, deleted)
        handler.table.update(StoredRecord(record, stamp.serverSeq))
        handler.afterWrite(write, record, previous = stored)
    }

    private fun <T : OwnedRecord> check(
        handler: OwnedSyncHandler<T>,
        record: T,
        previous: T?,
    ) {
        val json = handler.encode(record)
        val valid =
            record.createdAt.isStorable &&
                json.toString().length <= MAX_RECORD_LENGTH &&
                json.hasStorableTexts() &&
                handler.isValid(write, record, previous)
        if (!valid) reject(RejectionReason.INVALID_PAYLOAD)
    }

    private fun <T : OwnedRecord> decode(
        handler: OwnedSyncHandler<T>,
        json: JsonObject,
    ): T =
        try {
            handler.decode(json)
        } catch (e: IllegalArgumentException) {
            // The message quotes the payload, so only the kind of problem is logged.
            log.d { "Cannot read a record of type ${handler.entity.name}: ${e::class.simpleName}" }
            reject(RejectionReason.INVALID_PAYLOAD)
        }

    /** What the client has to restore. Null if there is no such record or it is none of the user's business. */
    private fun currentState(
        handler: SyncHandler<*>,
        recordId: String,
    ): Change? = if (Ids.isValid(recordId)) visibleChange(handler, recordId) else null

    private fun <T : SyncRecord> visibleChange(
        handler: SyncHandler<T>,
        recordId: String,
    ): Change? =
        handler.table
            .find(recordId)
            ?.takeIf { (record) -> record !is OwnedRecord || AccessPolicy.canRead(principal, record.owner) }
            ?.let(handler::toChange)

    private fun <R> undoneIfRejected(block: () -> R): R {
        val savepoint = transaction.connection.setSavepoint("mutation")
        return try {
            block().also { transaction.connection.releaseSavepoint(savepoint) }
        } catch (e: RejectedException) {
            transaction.connection.rollback(savepoint)
            throw e
        } catch (e: SQLException) {
            // A value the checks above let through but the database does not accept. Failing the whole push would make
            // the client repeat it forever.
            if (!e.isCausedByValue()) throw e
            log.w { "The database refused a value, SQL state ${e.sqlState}" }
            transaction.connection.rollback(savepoint)
            reject(RejectionReason.INVALID_PAYLOAD)
        }
    }

    /** Class 22 is "data exception", class 23 "integrity constraint violation". */
    private fun SQLException.isCausedByValue() = sqlState.orEmpty().take(2) in setOf("22", "23")

    private fun reject(reason: RejectionReason): Nothing = throw RejectedException(reason)

    private class RejectedException(
        val reason: RejectionReason,
    ) : RuntimeException(reason.name)

    private companion object {
        /** In characters of JSON. Keeps a page of a pull small enough, and is far more than a real record needs. */
        const val MAX_RECORD_LENGTH = 100_000
        val log = logger<PushProcessor>()
    }
}

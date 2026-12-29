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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.sql.SQLException
import kotlin.time.Instant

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
            val status = applyOnce(handler ?: reject(RejectionReason.UNKNOWN_ENTITY), mutation)
            MutationResult(mutation.mutationId, status)
        } catch (e: RejectedException) {
            val current = handler?.let { currentState(it, mutation.recordId) }
            MutationResult(mutation.mutationId, MutationStatus.REJECTED, e.reason, current)
        }
    }

    private fun applyOnce(
        handler: SyncHandler<*>,
        mutation: Mutation,
    ): MutationStatus {
        if (!Ids.isValid(mutation.mutationId) || !Ids.isValid(mutation.recordId)) {
            reject(RejectionReason.INVALID_PAYLOAD)
        }
        val appliedAt = MutationsTable.appliedAt(principal.userId, mutation.mutationId)
        if (appliedAt != null) {
            write.recogniseEarlierPush(appliedAt)
            return MutationStatus.ALREADY_APPLIED
        }
        return undoneIfRejected {
            when (handler) {
                is OwnedSyncHandler<*> -> apply(handler, mutation)

                // Global configuration: nobody can change it through the API yet.
                else -> reject(RejectionReason.FORBIDDEN)
            }.also { MutationsTable.add(principal.userId, mutation.mutationId, write.now) }
        }
    }

    private fun <T : OwnedRecord> apply(
        handler: OwnedSyncHandler<T>,
        mutation: Mutation,
    ): MutationStatus {
        val stored = handler.table.find(mutation.recordId)?.record
        if (mutation.op == MutationOp.CREATE) {
            if (stored != null) reject(RejectionReason.ALREADY_EXISTS)
            create(handler, mutation)
            return MutationStatus.APPLIED
        }

        if (stored != null && !AccessPolicy.canWrite(principal, stored.owner)) reject(RejectionReason.FORBIDDEN)
        if (stored == null || stored.deletedAt != null) {
            // Deleting something that is already gone is what the user wanted.
            if (mutation.op == MutationOp.DELETE) return MutationStatus.APPLIED
            reject(RejectionReason.NOT_FOUND)
        }

        val foreignChange = write.lastForeignChange(handler.entity, stored.id, stored.updatedAt)
        if (mutation.op == MutationOp.UPDATE) update(handler, stored, mutation) else delete(handler, stored)

        val base = mutation.baseUpdatedAt
        return if (base != null && foreignChange != null && foreignChange > base) {
            MutationStatus.OVERWROTE_NEWER
        } else {
            MutationStatus.APPLIED
        }
    }

    private fun <T : OwnedRecord> create(
        handler: OwnedSyncHandler<T>,
        mutation: Mutation,
    ) {
        val sent = mutation.payload.filterKeys { it !in handler.entity.serverManagedFields }
        save(handler, JsonObject(sent), mutation.recordId, previous = null)
    }

    private fun <T : OwnedRecord> update(
        handler: OwnedSyncHandler<T>,
        stored: T,
        mutation: Mutation,
    ) {
        val changed = RecordPatch.apply(handler.entity, handler.encode(stored), mutation.payload)
        save(handler, changed, stored.id, previous = stored)
    }

    private fun <T : OwnedRecord> save(
        handler: OwnedSyncHandler<T>,
        json: JsonObject,
        recordId: String,
        previous: T?,
    ) {
        val stamp = write.stamp(handler.entity, recordId, previous?.updatedAt)
        val record = decode(handler, json, stamp.updatedAt, deletedAt = null)
        if (record.id != recordId) reject(RejectionReason.INVALID_PAYLOAD)
        if (!AccessPolicy.canWrite(principal, record.owner)) reject(RejectionReason.FORBIDDEN)
        val valid =
            record.createdAt.isStorable &&
                handler.encode(record).hasStorableTexts() &&
                handler.isValid(write, record, previous)
        if (!valid) reject(RejectionReason.INVALID_PAYLOAD)

        val stored = StoredRecord(record, stamp.serverSeq)
        if (previous == null) handler.table.insert(stored) else handler.table.update(stored)
        handler.afterWrite(write, record, previous)
    }

    private fun <T : OwnedRecord> delete(
        handler: OwnedSyncHandler<T>,
        stored: T,
    ) {
        val stamp = write.stamp(handler.entity, stored.id, stored.updatedAt)
        val deleted = decode(handler, handler.encode(stored), stamp.updatedAt, deletedAt = stamp.updatedAt)
        handler.table.update(StoredRecord(deleted, stamp.serverSeq))
        handler.afterWrite(write, deleted, stored)
    }

    private fun <T : OwnedRecord> decode(
        handler: OwnedSyncHandler<T>,
        json: JsonObject,
        updatedAt: Instant,
        deletedAt: Instant?,
    ): T {
        val envelope =
            mapOf(
                "updatedAt" to JsonPrimitive(updatedAt.toString()),
                "deletedAt" to (deletedAt?.let { JsonPrimitive(it.toString()) } ?: JsonNull),
            )
        return try {
            handler.decode(JsonObject(json + envelope))
        } catch (e: IllegalArgumentException) {
            // The message quotes the payload, so only the kind of problem is logged.
            log.d { "Cannot read a record of type ${handler.entity.name}: ${e::class.simpleName}" }
            reject(RejectionReason.INVALID_PAYLOAD)
        }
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
        val log = logger<PushProcessor>()
    }
}

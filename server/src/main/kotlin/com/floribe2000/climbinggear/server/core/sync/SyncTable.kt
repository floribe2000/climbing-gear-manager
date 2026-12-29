package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.OwnerType
import com.floribe2000.climbinggear.core.sync.OwnedRecord
import com.floribe2000.climbinggear.core.sync.SyncRecord
import com.floribe2000.climbinggear.server.core.database.instant
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import kotlin.uuid.Uuid

/** A record together with the position of its last change. */
data class StoredRecord<T : SyncRecord>(
    val record: T,
    val serverSeq: Long,
)

/** A table with one kind of synchronised record. All functions need a running transaction. */
abstract class SyncTable<T : SyncRecord>(
    name: String,
) : Table(name) {
    val id = uuid("id")
    val updatedAt = instant("updated_at")
    val deletedAt = instant("deleted_at").nullable()
    val serverSeq = long("server_seq")

    override val primaryKey = PrimaryKey(id)

    protected abstract fun toRecord(row: ResultRow): T

    /** Which records these [owners] may see. */
    protected abstract fun visibleTo(owners: Set<OwnerRef>): Op<Boolean>

    /** Also finds deleted records. */
    fun find(recordId: String): StoredRecord<T>? =
        selectAll().where { id eq Uuid.parse(recordId) }.map(::toStoredRecord).singleOrNull()

    fun changesSince(
        cursor: Long,
        owners: Set<OwnerRef>,
        limit: Int,
    ): List<StoredRecord<T>> =
        selectAll()
            .where { visibleTo(owners) and (serverSeq greater cursor) }
            .orderBy(serverSeq, SortOrder.ASC)
            .limit(limit)
            .map(::toStoredRecord)

    private fun toStoredRecord(row: ResultRow) = StoredRecord(toRecord(row), row[serverSeq])
}

/** A table whose records belong to somebody. */
abstract class OwnedSyncTable<T : OwnedRecord>(
    name: String,
) : SyncTable<T>(name) {
    val ownerType = enumerationByName<OwnerType>("owner_type", OWNER_TYPE_LENGTH)
    val ownerId = uuid("owner_id")
    val createdAt = instant("created_at")

    /** Sets the columns that only this kind of record has. */
    protected abstract fun setColumns(
        row: UpdateBuilder<*>,
        record: T,
    )

    fun insert(stored: StoredRecord<T>) {
        insert { row ->
            row[id] = Uuid.parse(stored.record.id)
            setAllColumns(row, stored)
        }
    }

    fun update(stored: StoredRecord<T>) {
        update({ id eq Uuid.parse(stored.record.id) }) { row -> setAllColumns(row, stored) }
    }

    protected fun ownerOf(row: ResultRow) = OwnerRef(row[ownerType], row[ownerId].toString())

    override fun visibleTo(owners: Set<OwnerRef>): Op<Boolean> =
        owners
            .map { (ownerType eq it.type) and (ownerId eq Uuid.parse(it.id)) }
            .fold(Op.FALSE as Op<Boolean>) { any, owner -> any or owner }

    private fun setAllColumns(
        row: UpdateBuilder<*>,
        stored: StoredRecord<T>,
    ) {
        val record = stored.record
        row[ownerType] = record.owner.type
        row[ownerId] = Uuid.parse(record.owner.id)
        row[createdAt] = record.createdAt
        row[updatedAt] = record.updatedAt
        row[deletedAt] = record.deletedAt
        row[serverSeq] = stored.serverSeq
        setColumns(row, record)
    }

    private companion object {
        const val OWNER_TYPE_LENGTH = 16
    }
}

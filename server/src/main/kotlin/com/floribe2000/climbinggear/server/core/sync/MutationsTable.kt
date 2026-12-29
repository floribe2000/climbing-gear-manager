package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.server.core.database.instant
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import kotlin.time.Instant
import kotlin.uuid.Uuid

/** Remembers applied mutations. Rejected ones are not listed: repeating them gives the reason again. */
internal object MutationsTable : Table("sync_mutations") {
    private val userId = uuid("user_id")
    private val mutationId = uuid("mutation_id")
    private val appliedAt = instant("applied_at")

    override val primaryKey = PrimaryKey(userId, mutationId)

    fun appliedAt(
        user: String,
        mutation: String,
    ): Instant? =
        select(appliedAt)
            .where { (userId eq Uuid.parse(user)) and (mutationId eq Uuid.parse(mutation)) }
            .singleOrNull()
            ?.get(appliedAt)

    fun lastPush(): Instant? {
        val latest = appliedAt.max()
        return select(latest).single()[latest]
    }

    fun add(
        user: String,
        mutation: String,
        time: Instant,
    ) {
        insert {
            it[userId] = Uuid.parse(user)
            it[mutationId] = Uuid.parse(mutation)
            it[appliedAt] = time
        }
    }
}

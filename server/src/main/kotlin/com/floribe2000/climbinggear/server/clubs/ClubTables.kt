package com.floribe2000.climbinggear.server.clubs

import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubMembership
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.server.core.sync.OwnedSyncTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.selectAll
import kotlin.uuid.Uuid

internal object ClubsTable : OwnedSyncTable<Club>("clubs") {
    private val name = text("name")

    fun all(): List<Club> =
        selectAll()
            .where { deletedAt.isNull() }
            .orderBy(name)
            .map(::toRecord)

    override fun toRecord(row: ResultRow) =
        Club(
            id = row[id].toString(),
            owner = ownerOf(row),
            name = row[name],
            createdAt = row[createdAt],
            updatedAt = row[updatedAt],
            deletedAt = row[deletedAt],
        )

    override fun setColumns(
        row: UpdateBuilder<*>,
        record: Club,
    ) {
        row[name] = record.name
    }
}

internal object MembershipsTable : OwnedSyncTable<ClubMembership>("club_memberships") {
    private val clubId = uuid("club_id")

    fun all(): List<ClubMembership> = selectAll().where { deletedAt.isNull() }.map(::toRecord)

    fun ofClub(club: String): List<ClubMembership> =
        selectAll().where { (clubId eq Uuid.parse(club)) and deletedAt.isNull() }.map(::toRecord)

    fun clubsOf(user: String): Set<String> =
        selectAll()
            .where { visibleTo(OwnerRef.user(user)) and deletedAt.isNull() }
            .mapTo(mutableSetOf()) { it[clubId].toString() }

    override fun toRecord(row: ResultRow) =
        ClubMembership(
            id = row[id].toString(),
            owner = ownerOf(row),
            clubId = row[clubId].toString(),
            createdAt = row[createdAt],
            updatedAt = row[updatedAt],
            deletedAt = row[deletedAt],
        )

    override fun setColumns(
        row: UpdateBuilder<*>,
        record: ClubMembership,
    ) {
        row[clubId] = Uuid.parse(record.clubId)
    }
}

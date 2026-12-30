package com.floribe2000.climbinggear.server.clubs

import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubChange
import com.floribe2000.climbinggear.contract.clubs.ClubDetails
import com.floribe2000.climbinggear.contract.clubs.ClubMembership
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.server.account.api.Users
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.core.logging.logger
import com.floribe2000.climbinggear.server.core.sync.StoredRecord
import com.floribe2000.climbinggear.server.core.sync.SyncService
import com.floribe2000.climbinggear.server.core.sync.SyncWrite

/** Creates clubs and decides who belongs to them. Whether the user may do that has to be checked before. */
class ClubAdministration(
    private val database: GearDatabase,
    private val sync: SyncService,
    private val users: Users,
) {
    suspend fun all(): List<ClubDetails> =
        database.readSnapshot {
            val members = MembershipsTable.all().groupBy({ it.clubId }, { it.owner.id })
            ClubsTable.all().map { ClubDetails(it.id, it.name, members[it.id].orEmpty().toSet()) }
        }

    /**
     * Creates the club or changes it. What stays the same is not written, so members do not load it again.
     *
     * @return null if one of the members does not exist
     */
    suspend fun save(
        principal: Principal,
        clubId: String,
        change: ClubChange,
    ): ClubDetails? =
        sync.write(principal) { write ->
            if (!users.exist(change.memberIds)) return@write null
            saveClub(write, clubId, change.name)
            saveMembers(write, clubId, change.memberIds)
            ClubDetails(clubId, change.name, change.memberIds)
        }

    private fun saveClub(
        write: SyncWrite,
        clubId: String,
        name: String,
    ) {
        val stored = ClubsTable.find(clubId)?.record
        if (stored?.name == name) return
        val stamp = write.stamp(Club.ENTITY, clubId, stored?.updatedAt)
        if (stored == null) {
            val club =
                Club(clubId, OwnerRef.club(clubId), name, createdAt = stamp.updatedAt, updatedAt = stamp.updatedAt)
            ClubsTable.insert(StoredRecord(club, stamp.serverSeq))
        } else {
            ClubsTable.update(StoredRecord(stored.copy(name = name, updatedAt = stamp.updatedAt), stamp.serverSeq))
        }
    }

    private fun saveMembers(
        write: SyncWrite,
        clubId: String,
        memberIds: Set<String>,
    ) {
        val before = MembershipsTable.ofClub(clubId)
        val leaving = before.filter { it.owner.id !in memberIds }
        val joining = memberIds - before.mapTo(mutableSetOf()) { it.owner.id }
        leaving.forEach {
            val (time, serverSeq) = write.stamp(ClubMembership.ENTITY, it.id, it.updatedAt)
            MembershipsTable.update(StoredRecord(it.copy(updatedAt = time, deletedAt = time), serverSeq))
        }
        joining.forEach {
            val id = Ids.new()
            val (time, serverSeq) = write.stamp(ClubMembership.ENTITY, id, previousUpdatedAt = null)
            val membership = ClubMembership(id, OwnerRef.user(it), clubId, createdAt = time, updatedAt = time)
            MembershipsTable.insert(StoredRecord(membership, serverSeq))
        }
        log.i { "Club $clubId: ${joining.size} members joined, ${leaving.size} left" }
    }

    private companion object {
        val log = logger<ClubAdministration>()
    }
}

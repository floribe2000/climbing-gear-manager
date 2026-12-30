package com.floribe2000.climbinggear.client.clubs

import com.floribe2000.climbinggear.client.core.sync.JoinedClubs
import com.floribe2000.climbinggear.client.core.sync.SyncHandler
import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubMembership
import com.floribe2000.climbinggear.core.ownership.OwnerRef

class ClubSyncHandler(
    private val dao: ClubDao,
) : SyncHandler<Club>(Club.ENTITY, Club.serializer()) {
    override suspend fun save(record: Club) = dao.save(ClubEntity(record.id, record.name))

    override suspend fun localIds(owner: OwnerRef): List<String> = owner.clubId?.let { dao.clubIds(it) }.orEmpty()

    override suspend fun remove(id: String) = dao.removeClub(id)
}

class ClubMembershipSyncHandler(
    private val dao: ClubDao,
) : SyncHandler<ClubMembership>(ClubMembership.ENTITY, ClubMembership.serializer()),
    JoinedClubs {
    override suspend fun save(record: ClubMembership) = dao.save(ClubMembershipEntity(record.id, record.clubId))

    override suspend fun localIds(owner: OwnerRef): List<String> =
        if (owner.clubId == null) dao.membershipIds() else emptyList()

    override suspend fun remove(id: String) = dao.removeMembership(id)

    override suspend fun clubIds(): Set<String> = dao.joinedClubIds().toSet()
}

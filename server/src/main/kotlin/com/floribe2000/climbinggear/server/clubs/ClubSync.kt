package com.floribe2000.climbinggear.server.clubs

import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubMembership
import com.floribe2000.climbinggear.server.clubs.api.Memberships
import com.floribe2000.climbinggear.server.core.sync.SyncHandler

/** Clubs can only be read by a client. They change through [ClubAdministration]. */
class ClubSync : SyncHandler<Club>(Club.ENTITY, Club.serializer(), ClubsTable)

/** Memberships can only be read by a client, otherwise users could let themselves into a club. */
class MembershipSync :
    SyncHandler<ClubMembership>(ClubMembership.ENTITY, ClubMembership.serializer(), MembershipsTable),
    Memberships {
    override fun clubsOf(userId: String): Set<String> = MembershipsTable.clubsOf(userId)
}

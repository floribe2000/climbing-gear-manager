package com.floribe2000.climbinggear.client.clubs

import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.contract.account.UserList
import com.floribe2000.climbinggear.contract.account.UserSummary
import com.floribe2000.climbinggear.contract.clubs.ClubChange
import com.floribe2000.climbinggear.contract.clubs.ClubDetails
import com.floribe2000.climbinggear.contract.clubs.ClubList
import com.floribe2000.climbinggear.contract.clubs.ClubsApi

/** Manages clubs directly on the server, so it needs a connection. All functions may throw an `ApiException`. */
class ClubAdminClient(
    private val api: ApiClient,
) {
    suspend fun clubs(): List<ClubDetails> = api.get(ClubsApi.ADMIN_CLUBS_PATH, ClubList.serializer()).clubs

    suspend fun users(): List<UserSummary> = api.get(AccountApi.ADMIN_USERS_PATH, UserList.serializer()).users

    suspend fun save(
        clubId: String,
        change: ClubChange,
    ): ClubDetails =
        api.put(
            path = "${ClubsApi.ADMIN_CLUBS_PATH}/$clubId",
            body = change,
            content = ClubChange.serializer(),
            answer = ClubDetails.serializer(),
        )
}

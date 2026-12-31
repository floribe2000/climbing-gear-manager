package com.floribe2000.climbinggear.client.core.sync

import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationResult
import com.floribe2000.climbinggear.core.sync.PullResponse
import com.floribe2000.climbinggear.core.sync.PushRequest
import com.floribe2000.climbinggear.core.sync.PushResponse
import com.floribe2000.climbinggear.core.sync.SyncApi

class SyncApiClient(
    private val api: ApiClient,
) {
    suspend fun push(mutations: List<Mutation>): List<MutationResult> =
        api
            .post(
                path = SyncApi.PUSH_PATH,
                body = PushRequest(mutations),
                content = PushRequest.serializer(),
                answer = PushResponse.serializer(),
            ).results

    /** Reads the stream of [owner], which is the signed-in user or one of the user's clubs. */
    suspend fun pull(
        owner: OwnerRef,
        since: Long,
    ): PullResponse =
        api.get(
            path = owner.clubId?.let(SyncApi::clubPullPath) ?: SyncApi.PULL_PATH,
            answer = PullResponse.serializer(),
            parameters = mapOf(SyncApi.SINCE_PARAMETER to since, SyncApi.LIMIT_PARAMETER to SyncApi.PULL_LIMIT),
        )
}

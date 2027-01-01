package com.floribe2000.climbinggear.client

import com.floribe2000.climbinggear.client.core.net.ApiClient
import com.floribe2000.climbinggear.client.core.net.ApiSession
import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.contract.account.MeResponse
import com.floribe2000.climbinggear.contract.account.Roles
import com.floribe2000.climbinggear.contract.account.UserList
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.contract.account.UserSummary
import com.floribe2000.climbinggear.contract.clubs.Club
import com.floribe2000.climbinggear.contract.clubs.ClubChange
import com.floribe2000.climbinggear.contract.clubs.ClubDetails
import com.floribe2000.climbinggear.contract.clubs.ClubList
import com.floribe2000.climbinggear.contract.clubs.ClubMembership
import com.floribe2000.climbinggear.contract.clubs.ClubsApi
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.GearConfigApi
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.MaterialList
import com.floribe2000.climbinggear.contract.gearconfig.QuestionList
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionRules
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.Change
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.MutationResult
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.core.sync.PullResponse
import com.floribe2000.climbinggear.core.sync.PushRequest
import com.floribe2000.climbinggear.core.sync.PushResponse
import com.floribe2000.climbinggear.core.sync.RecordPatch
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.core.sync.SyncRecord
import com.floribe2000.climbinggear.core.sync.Tombstone
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** A small stand-in for the server that follows the documented rules of the sync messages. */
class FakeServer {
    private val entities =
        listOf(GearItem.ENTITY, Inspection.ENTITY, InspectionSession.ENTITY, Kit.ENTITY, UserSettings.ENTITY)
            .associateBy { it.name }
    private val changes = mutableMapOf<Pair<String, String>, Change>()

    /** The clubs that records belong to. All others are the user's own. */
    private val clubIds = mutableMapOf<Pair<String, String>, String>()
    private val clubs = mutableMapOf<String, ClubDetails>()
    private var sequence = 0L

    val pushed = mutableListOf<List<Mutation>>()
    val pulledSince = mutableListOf<Long>()
    val clubsPulledSince = mutableListOf<Pair<String, Long>>()

    /** What the server answers instead of a page of this club. */
    val clubProblems = mutableMapOf<String, HttpStatusCode>()
    val user = testUser.copy(roles = setOf(Roles.ADMIN))
    private val otherUser = UserSummary("u2", "ben")
    var pageSize = SyncApi.PULL_LIMIT
    var isOnline = true
    var resyncOnce = false

    /** Called with the path of the request, after pushed changes were stored and before the answer is sent. */
    var beforeAnswer: suspend (path: String) -> Unit = {}

    /** Reasons for refusing mutations, by record id. */
    val refusals = mutableMapOf<String, RejectionReason>()

    val api =
        ApiClient(
            HttpClient(
                MockEngine { request ->
                    if (!isOnline) throw IOException("offline")
                    val path = request.url.encodedPath
                    val since = request.url.parameters[SyncApi.SINCE_PARAMETER]
                    val body = request.body.toByteArray().decodeToString()
                    val clubId =
                        path.removePrefix(CLUB_PULL_PREFIX).substringBefore('/').takeIf {
                            CLUB_PULL_PREFIX in
                                path
                        }
                    val problem = clubId?.let { problemOf(it) }
                    val answer =
                        when {
                            problem != null -> {
                                ""
                            }

                            path == AccountApi.ME_PATH -> {
                                GearJson.encodeToString(
                                    MeResponse(user, minClientVersion = 0),
                                )
                            }

                            path == SyncApi.PULL_PATH -> {
                                GearJson.encodeToString(pull(since!!.toLong(), clubId = null))
                            }

                            clubId != null -> {
                                GearJson.encodeToString(pull(since!!.toLong(), clubId))
                            }

                            path == SyncApi.PUSH_PATH -> {
                                GearJson.encodeToString(push(GearJson.decodeFromString(body)))
                            }

                            else -> {
                                administrate(path, body)
                            }
                        }
                    beforeAnswer(path)
                    respond(answer, problem ?: HttpStatusCode.OK)
                },
            ),
            baseUrl = "https://gear.example.org",
            session = NoTokens,
        )

    fun <T : SyncRecord> put(
        entity: SyncEntity,
        serializer: KSerializer<T>,
        record: T,
    ) = store(entity.name, record.id, GearJson.encodeToJsonElement(serializer, record).jsonObject)

    fun put(item: GearItem) = put(GearItem.ENTITY, GearItem.serializer(), item)

    fun addClub(
        id: String,
        name: String = id,
    ) {
        clubs[id] = ClubDetails(id, name, memberIds = emptySet())
        put(Club.ENTITY, Club.serializer(), Club(id, OwnerRef.club(id), name, now(), now()))
    }

    /** What another admin does in the meantime. Does not add the memberships to the sync, see [join]. */
    fun changeClub(
        id: String,
        name: String,
        vararg memberIds: String,
    ) {
        clubs[id] = ClubDetails(id, name, memberIds.toSet())
    }

    fun club(id: String): ClubDetails? = clubs[id]

    fun join(clubId: String) {
        val membership = ClubMembership("in-$clubId", OwnerRef.user(testUser.id), clubId, now(), now())
        put(ClubMembership.ENTITY, ClubMembership.serializer(), membership)
    }

    fun leave(clubId: String) = delete(ClubMembership.ENTITY.name, "in-$clubId")

    private fun isMember(clubId: String) = changes[ClubMembership.ENTITY.name to "in-$clubId"]?.record != null

    private fun problemOf(clubId: String) =
        clubProblems[clubId] ?: HttpStatusCode.Forbidden.takeIf { !isMember(clubId) }

    private fun administrate(
        path: String,
        body: String,
    ): String {
        if (path == AccountApi.ADMIN_USERS_PATH) {
            return GearJson.encodeToString(UserList(listOf(UserSummary(testUser.id, testUser.username), otherUser)))
        }
        if (path == GearConfigApi.ADMIN_MATERIALS_PATH) {
            val saved = GearJson.decodeFromString<MaterialList>(body).materials.map { it.copy(updatedAt = now()) }
            saved.forEach { put(Material.ENTITY, Material.serializer(), it) }
            return GearJson.encodeToString(MaterialList(saved))
        }
        if (path == GearConfigApi.ADMIN_QUESTIONS_PATH) {
            val saved = GearJson.decodeFromString<QuestionList>(body).questions.map { it.copy(updatedAt = now()) }
            saved.forEach { put(ChecklistQuestion.ENTITY, ChecklistQuestion.serializer(), it) }
            return GearJson.encodeToString(QuestionList(saved))
        }
        if (path == ClubsApi.ADMIN_CLUBS_PATH) return GearJson.encodeToString(ClubList(clubs.values.toList()))
        val id = path.substringAfterLast('/')
        val change = GearJson.decodeFromString<ClubChange>(body)
        addClub(id, change.name)
        clubs[id] = ClubDetails(id, change.name, change.memberIds)
        if (testUser.id in change.memberIds) {
            join(id)
        } else if (isMember(id)) {
            leave(id)
        }
        return GearJson.encodeToString(clubs.getValue(id))
    }

    /** A record without any of the fields that the app expects. */
    fun putRaw(
        entity: SyncEntity,
        id: String,
    ) = store(entity.name, id, JsonObject(mapOf("id" to JsonPrimitive(id))))

    fun item(id: String): GearItem? =
        changes[GearItem.ENTITY.name to id]?.record?.let { GearJson.decodeFromJsonElement(GearItem.serializer(), it) }

    fun items(): List<GearItem> = records(GearItem.ENTITY, GearItem.serializer())

    fun materials(): List<Material> = records(Material.ENTITY, Material.serializer()).sortedBy { it.sortOrder }

    fun questions(): List<ChecklistQuestion> =
        records(ChecklistQuestion.ENTITY, ChecklistQuestion.serializer()).sortedBy { it.sortOrder }

    private fun <T : SyncRecord> records(
        entity: SyncEntity,
        serializer: KSerializer<T>,
    ): List<T> =
        changes
            .filterKeys { (name) -> name == entity.name }
            .values
            .mapNotNull { change -> change.record?.let { GearJson.decodeFromJsonElement(serializer, it) } }

    fun put(question: ChecklistQuestion) = put(ChecklistQuestion.ENTITY, ChecklistQuestion.serializer(), question)

    fun put(settings: UserSettings) = put(UserSettings.ENTITY, UserSettings.serializer(), settings)

    fun put(kit: Kit) = put(Kit.ENTITY, Kit.serializer(), kit)

    fun put(session: InspectionSession) = put(InspectionSession.ENTITY, InspectionSession.serializer(), session)

    fun put(inspection: Inspection) = put(Inspection.ENTITY, Inspection.serializer(), inspection)

    fun sessions(): List<InspectionSession> = records(InspectionSession.ENTITY, InspectionSession.serializer())

    fun inspections(): List<Inspection> = records(Inspection.ENTITY, Inspection.serializer())

    fun kits(): List<Kit> = records(Kit.ENTITY, Kit.serializer())

    /** As if the record had never existed, for example after losing access to it. */
    fun forget(
        entity: SyncEntity,
        id: String,
    ) = changes.remove(entity.name to id)

    fun delete(
        entity: String,
        id: String,
    ) {
        changes[entity to id] = Change(entity, ++sequence, tombstone = Tombstone(id, now()))
    }

    private fun now() = testTime + sequence.seconds

    private fun store(
        entity: String,
        id: String,
        record: JsonObject,
    ) {
        changes[entity to id] = Change(entity, ++sequence, record = record)
        record.clubId?.let { clubIds[entity to id] = it }
    }

    private fun pull(
        since: Long,
        clubId: String?,
    ): PullResponse {
        if (clubId == null) pulledSince += since else clubsPulledSince += clubId to since
        if (resyncOnce && since != SyncApi.INITIAL_CURSOR) {
            resyncOnce = false
            return PullResponse(emptyList(), next = since, hasMore = false, resync = true)
        }
        val news =
            changes
                .filterKeys { clubIds[it] == clubId }
                .values
                .filter { it.serverSeq > since }
                .sortedBy { it.serverSeq }
        val page = news.take(pageSize)
        return PullResponse(page, next = page.lastOrNull()?.serverSeq ?: since, hasMore = page.size < news.size)
    }

    private fun push(request: PushRequest): PushResponse {
        pushed += request.mutations
        return PushResponse(request.mutations.map(::answer))
    }

    private fun answer(mutation: Mutation): MutationResult {
        val entity = entities.getValue(mutation.entity)
        val current = changes[mutation.entity to mutation.recordId]
        val clubId = clubIds[mutation.entity to mutation.recordId] ?: mutation.payload.clubId
        if (clubId != null && !isMember(clubId)) {
            return MutationResult(mutation.mutationId, MutationStatus.REJECTED, reason = RejectionReason.FORBIDDEN)
        }
        val refusal =
            refusals[mutation.recordId]
                ?: RejectionReason.NOT_FOUND.takeIf { mutation.op == MutationOp.UPDATE && current?.record == null }
        if (refusal != null) {
            return MutationResult(
                mutation.mutationId,
                MutationStatus.REJECTED,
                reason = refusal,
                current = current,
            )
        }
        val updatedAt = testTime + (sequence + 1).seconds
        when (mutation.op) {
            MutationOp.CREATE -> {
                store(entity.name, mutation.recordId, RecordPatch.create(entity, mutation.payload, updatedAt))
                if (entity == Inspection.ENTITY) applyInspection(mutation.payload, updatedAt.toString())
            }

            MutationOp.UPDATE -> {
                val updated = RecordPatch.apply(entity, current!!.record!!, mutation.payload)
                store(entity.name, mutation.recordId, RecordPatch.create(entity, updated, updatedAt))
            }

            MutationOp.DELETE -> {
                delete(entity.name, mutation.recordId)
            }
        }
        return MutationResult(mutation.mutationId, MutationStatus.APPLIED, updatedAt = updatedAt)
    }

    private fun applyInspection(
        payload: JsonObject,
        updatedAt: String,
    ) {
        val record = RecordPatch.create(Inspection.ENTITY, payload, Instant.parse(updatedAt))
        val inspection = GearJson.decodeFromJsonElement(Inspection.serializer(), record)
        item(inspection.itemId)?.let { put(InspectionRules.apply(it, inspection, others = emptyList())) }
    }

    private val JsonObject.clubId: String?
        get() = get("owner")?.let { GearJson.decodeFromJsonElement(OwnerRef.serializer(), it) }?.clubId

    private companion object {
        val CLUB_PULL_PREFIX = SyncApi.clubPullPath("").removeSuffix("/pull")
    }

    private object NoTokens : ApiSession {
        override suspend fun accessToken(): String? = null

        override suspend fun renewAccessToken(rejected: String): String? = null

        override suspend fun onUnauthorized() = Unit
    }
}

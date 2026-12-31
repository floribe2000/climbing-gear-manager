package com.floribe2000.climbinggear.server

import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.contract.account.MeResponse
import com.floribe2000.climbinggear.contract.account.Roles
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.contract.clubs.ClubChange
import com.floribe2000.climbinggear.contract.clubs.ClubsApi
import com.floribe2000.climbinggear.contract.export.ExportApi
import com.floribe2000.climbinggear.contract.export.GearExport
import com.floribe2000.climbinggear.contract.gearconfig.ChecklistQuestion
import com.floribe2000.climbinggear.contract.gearconfig.GearConfigApi
import com.floribe2000.climbinggear.contract.gearconfig.Material
import com.floribe2000.climbinggear.contract.gearconfig.MaterialList
import com.floribe2000.climbinggear.contract.gearconfig.QuestionList
import com.floribe2000.climbinggear.contract.inspections.Inspection
import com.floribe2000.climbinggear.contract.inspections.InspectionOutcome
import com.floribe2000.climbinggear.contract.inspections.InspectionSession
import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.contract.inventory.Kit
import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.Change
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.MutationResult
import com.floribe2000.climbinggear.core.sync.OwnedRecord
import com.floribe2000.climbinggear.core.sync.PullResponse
import com.floribe2000.climbinggear.core.sync.PushRequest
import com.floribe2000.climbinggear.core.sync.PushResponse
import com.floribe2000.climbinggear.core.sync.RecordPatch
import com.floribe2000.climbinggear.core.sync.SyncApi
import com.floribe2000.climbinggear.core.sync.SyncEntity
import com.floribe2000.climbinggear.server.core.ServerConfig
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.shell.gearServer
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.Application
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.File
import kotlin.time.Instant

/** From the migration that creates the default materials. */
const val NYLON = "6d0f7a52-3c1e-4b0e-9a55-0c5b1f0e0001"
const val ALUMINIUM = "6d0f7a52-3c1e-4b0e-9a55-0c5b1f0e0003"

/** Runs the complete server, as it is started in production, against a real Postgres. */
fun withServer(
    issuer: String = TestIssuer.url,
    webRoot: File? = null,
    database: () -> GearDatabase = { TestDatabase.shared },
    block: suspend ApplicationTestBuilder.() -> Unit,
) = testApplication {
    application {
        gearServer(ServerConfig("unused", oidcIssuer = issuer, oidcAudience = AUDIENCE, webRoot = webRoot), database())
    }
    client = createClient { followRedirects = false }
    block()
}

/** A signed-in person with one device. */
class TestUser(
    private val client: HttpClient,
    val userId: String,
    private val token: String,
) {
    val owner get() = OwnerRef.user(userId)

    suspend fun push(vararg mutations: Mutation): List<MutationResult> {
        val response =
            client.post(SyncApi.PUSH_PATH) {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(GearJson.encodeToString(PushRequest(mutations.toList())))
            }
        response.status shouldBe HttpStatusCode.OK
        return GearJson.decodeFromString<PushResponse>(response.bodyAsText()).results
    }

    suspend fun pull(
        since: Long = 0,
        limit: Int = SyncApi.PULL_LIMIT,
        club: String? = null,
    ): PullResponse {
        val path = club?.let(SyncApi::clubPullPath) ?: SyncApi.PULL_PATH
        val response = get("$path?since=$since&limit=$limit")
        response.status shouldBe HttpStatusCode.OK
        return GearJson.decodeFromString(response.bodyAsText())
    }

    suspend fun get(path: String): HttpResponse = client.get(path) { bearerAuth(token) }

    suspend fun saveClub(
        id: String,
        name: String,
        vararg members: TestUser,
    ): HttpResponse = saveClub(id, ClubChange(name, members.mapTo(mutableSetOf()) { it.userId }))

    suspend fun saveClub(
        id: String,
        change: ClubChange,
    ): HttpResponse = put("${ClubsApi.ADMIN_CLUBS_PATH}/$id", GearJson.encodeToString(change))

    suspend fun saveMaterials(vararg materials: Material): HttpResponse =
        put(GearConfigApi.ADMIN_MATERIALS_PATH, GearJson.encodeToString(MaterialList(materials.toList())))

    suspend fun saveQuestions(vararg questions: ChecklistQuestion): HttpResponse =
        put(GearConfigApi.ADMIN_QUESTIONS_PATH, GearJson.encodeToString(QuestionList(questions.toList())))

    private suspend fun put(
        path: String,
        json: String,
    ): HttpResponse =
        client.put(path) {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(json)
        }

    suspend fun materials(): List<Material> = pull().changes.records(Material.ENTITY, Material.serializer())

    suspend fun questions(): List<ChecklistQuestion> =
        pull().changes.records(ChecklistQuestion.ENTITY, ChecklistQuestion.serializer())

    suspend fun items(club: String? = null): List<GearItem> =
        pull(club = club).changes.records(GearItem.ENTITY, GearItem.serializer())

    suspend fun inspections(): List<Inspection> = pull().changes.records(Inspection.ENTITY, Inspection.serializer())

    suspend fun settings(): List<UserSettings> = pull().changes.records(UserSettings.ENTITY, UserSettings.serializer())

    suspend fun kits(): List<Kit> = pull().changes.records(Kit.ENTITY, Kit.serializer())

    suspend fun sessions(): List<InspectionSession> =
        pull().changes.records(InspectionSession.ENTITY, InspectionSession.serializer())

    suspend fun export(): GearExport {
        val response = client.get(ExportApi.EXPORT_PATH) { bearerAuth(token) }
        response.status shouldBe HttpStatusCode.OK
        return GearJson.decodeFromString(response.bodyAsText())
    }

    fun newKit(vararg itemIds: String) =
        Kit(
            id = Ids.new(),
            owner = owner,
            name = "Alpine rack",
            itemIds = itemIds.toList(),
            createdAt = Instant.parse("2026-12-01T10:00:00Z"),
            updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
        )

    fun newSession(vararg itemIds: String) =
        InspectionSession(
            id = Ids.new(),
            owner = owner,
            title = "Annual check",
            startedAt = Instant.parse("2026-12-01T10:00:00Z"),
            itemIds = itemIds.toList(),
            createdAt = Instant.parse("2026-12-01T10:00:00Z"),
            updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
        )

    fun newItem(
        tagId: String = "A1",
        id: String = Ids.new(),
    ) = GearItem(
        id = id,
        owner = owner,
        tagId = tagId,
        category = Category.CARABINER,
        materialId = ALUMINIUM,
        condition = Condition.GOOD,
        createdAt = Instant.parse("2026-12-01T10:00:00Z"),
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )

    fun newInspection(
        itemId: String,
        inspectedAt: LocalDate = LocalDate(2026, 12, 29),
    ) = Inspection(
        id = Ids.new(),
        owner = owner,
        itemId = itemId,
        inspectedAt = inspectedAt,
        inspectorId = userId,
        outcome = InspectionOutcome.PASS,
        resultingCondition = Condition.GOOD,
        createdAt = Instant.parse("2026-12-29T10:00:00Z"),
        updatedAt = Instant.parse("2026-12-29T10:00:00Z"),
    )
}

suspend fun ApplicationTestBuilder.newAdmin(): TestUser = newUser(roles = listOf(Roles.ADMIN))

/** Signs in somebody who has never been here before. */
suspend fun ApplicationTestBuilder.newUser(roles: List<String>? = null): TestUser {
    val token = TestIssuer.token(subject = Ids.new(), roles = roles)
    val response = client.get(AccountApi.ME_PATH) { bearerAuth(token) }
    response.status shouldBe HttpStatusCode.OK
    return TestUser(client, GearJson.decodeFromString<MeResponse>(response.bodyAsText()).user.id, token)
}

fun <T> List<Change>.records(
    entity: SyncEntity,
    serializer: KSerializer<T>,
): List<T> =
    filter { it.entity == entity.name }.mapNotNull { change ->
        change.record?.let { GearJson.decodeFromJsonElement(serializer, it) }
    }

fun create(item: GearItem) = create(GearItem.ENTITY, GearItem.serializer(), item)

fun create(kit: Kit) = create(Kit.ENTITY, Kit.serializer(), kit)

fun create(inspection: Inspection) = create(Inspection.ENTITY, Inspection.serializer(), inspection)

fun create(session: InspectionSession) = create(InspectionSession.ENTITY, InspectionSession.serializer(), session)

private fun <T : OwnedRecord> create(
    entity: SyncEntity,
    serializer: KSerializer<T>,
    record: T,
) = Mutation(
    mutationId = Ids.new(),
    entity = entity.name,
    op = MutationOp.CREATE,
    recordId = record.id,
    payload = RecordPatch.createPayload(entity, serializer, record),
)

fun update(
    entity: SyncEntity,
    recordId: String,
    base: Instant?,
    vararg fields: Pair<String, JsonElement>,
) = Mutation(Ids.new(), entity.name, MutationOp.UPDATE, recordId, JsonObject(mapOf(*fields)), base)

fun delete(
    entity: SyncEntity,
    recordId: String,
    base: Instant? = null,
) = Mutation(Ids.new(), entity.name, MutationOp.DELETE, recordId, baseUpdatedAt = base)

package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.server.NYLON
import com.floribe2000.climbinggear.server.TestDatabase
import com.floribe2000.climbinggear.server.account.Accounts
import com.floribe2000.climbinggear.server.clubs.MembershipSync
import com.floribe2000.climbinggear.server.core.auth.TokenIdentity
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.gearconfig.MaterialSync
import com.floribe2000.climbinggear.server.gearconfig.api.Materials
import com.floribe2000.climbinggear.server.inventory.GearItemSync
import com.floribe2000.climbinggear.server.records
import com.floribe2000.climbinggear.server.update
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonPrimitive
import java.sql.DriverManager
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class SyncServiceSpec :
    FunSpec({
        test("a push waits for another server that is still writing, so that changes appear in order") {
            val sync = SyncService(TestDatabase.shared, listOf(MaterialSync()), noClubs)
            val user = Principal(Ids.new())
            val unknown = Mutation(Ids.new(), "unknown", MutationOp.CREATE, Ids.new())
            val connection = DriverManager.getConnection(TestDatabase.jdbcUrl())
            connection.use {
                connection.autoCommit = false
                connection.createStatement().execute("SELECT pg_advisory_xact_lock(4327001)")
                coroutineScope {
                    val push = async(Dispatchers.IO) { sync.push(user, listOf(unknown)) }
                    delay(300.milliseconds)
                    push.isCompleted shouldBe false
                    connection.commit()
                    push.await() shouldHaveSize 1
                }
            }
        }

        test("a value that only the database refuses is rejected without failing the push") {
            val sync = SyncService(TestDatabase.shared, listOf(GearItemSync(EveryMaterialExists)), noClubs)
            val user = newPrincipal()
            val item = newItem(user, Clock.System.now())

            sync
                .push(user, listOf(create(item.copy(materialId = Ids.new())), create(item)))
                .map { it.result } shouldContainExactly listOf(MutationStatus.REJECTED, MutationStatus.APPLIED)
        }

        test("a member who is removed while the push waits cannot change the club any more") {
            val club = Ids.new()
            val sync = SyncService(TestDatabase.shared, listOf(GearItemSync(EveryMaterialExists)), noClubs)
            val user = newPrincipal().copy(clubIds = setOf(club))
            val item = newItem(user, Clock.System.now()).copy(owner = OwnerRef.club(club))

            sync.push(user, listOf(create(item))).single().reason shouldBe RejectionReason.FORBIDDEN
        }

        test("a conflict is noticed even if the clock of the server was set back") {
            var time = Clock.System.now()
            val materials = MaterialSync()
            val sync = SyncService(TestDatabase.shared, listOf(materials, GearItemSync(materials)), noClubs) { time }
            val user = newPrincipal()
            val item = newItem(user, time)
            sync.push(user, listOf(create(item)))
            val base =
                sync
                    .pull(OwnerRef.user(user.userId), since = 0, limit = 500)
                    .changes
                    .records(GearItem.ENTITY, GearItem.serializer())
                    .single()
                    .updatedAt
            time -= 1.hours

            suspend fun rename(name: String) =
                sync.push(user, listOf(update(GearItem.ENTITY, item.id, base, "name" to JsonPrimitive(name)))).single()

            rename("first").result shouldBe MutationStatus.APPLIED
            rename("second").result shouldBe MutationStatus.OVERWROTE_NEWER
        }
    })

private val noClubs = { _: String -> emptySet<String>() }

private object EveryMaterialExists : Materials {
    override fun exists(materialId: String) = true
}

private suspend fun newPrincipal(): Principal =
    Accounts(TestDatabase.shared, MembershipSync(), SyncService(TestDatabase.shared, emptyList(), noClubs))
        .signIn(TokenIdentity("issuer", Ids.new(), "climber", email = null, roles = emptySet()))

private fun newItem(
    user: Principal,
    time: Instant,
) = GearItem(
    id = Ids.new(),
    owner = OwnerRef.user(user.userId),
    tagId = "A1",
    category = Category.ROPE,
    materialId = NYLON,
    condition = Condition.NEW,
    createdAt = time,
    updatedAt = time,
)

package com.floribe2000.climbinggear.server.core.sync

import com.floribe2000.climbinggear.contract.inventory.Category
import com.floribe2000.climbinggear.contract.inventory.Condition
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.server.NYLON
import com.floribe2000.climbinggear.server.TestDatabase
import com.floribe2000.climbinggear.server.account.Accounts
import com.floribe2000.climbinggear.server.core.auth.TokenIdentity
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.gearconfig.MaterialSync
import com.floribe2000.climbinggear.server.inventory.GearItemSync
import com.floribe2000.climbinggear.server.records
import com.floribe2000.climbinggear.server.update
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

class SyncServiceSpec :
    FunSpec({
        test("a conflict is noticed even if the clock of the server was set back") {
            var time = Clock.System.now()
            val materials = MaterialSync()
            val sync = SyncService(TestDatabase.shared, listOf(materials, GearItemSync(materials))) { time }
            val user: Principal =
                Accounts(TestDatabase.shared)
                    .signIn(TokenIdentity("issuer", Ids.new(), "climber", email = null, roles = emptySet()))
            val item =
                GearItem(
                    id = Ids.new(),
                    owner = OwnerRef.user(user.userId),
                    tagId = "A1",
                    category = Category.ROPE,
                    materialId = NYLON,
                    condition = Condition.NEW,
                    createdAt = time,
                    updatedAt = time,
                )
            sync.push(user, listOf(create(item)))
            val base =
                sync
                    .pull(user, since = 0, limit = 500)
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

package com.floribe2000.climbinggear.server.account

import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.core.ownership.OwnerRef
import com.floribe2000.climbinggear.core.sync.Mutation
import com.floribe2000.climbinggear.core.sync.MutationOp
import com.floribe2000.climbinggear.core.sync.MutationStatus
import com.floribe2000.climbinggear.core.sync.MutationStatus.APPLIED
import com.floribe2000.climbinggear.core.sync.RecordPatch
import com.floribe2000.climbinggear.core.sync.RejectionReason
import com.floribe2000.climbinggear.server.TestDatabase
import com.floribe2000.climbinggear.server.TestIssuer
import com.floribe2000.climbinggear.server.clubs.MembershipSync
import com.floribe2000.climbinggear.server.core.auth.TokenIdentity
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.core.sync.SyncService
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.delete
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.records
import com.floribe2000.climbinggear.server.update
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonPrimitive
import org.flywaydb.core.Flyway

private fun change(
    settings: UserSettings,
    field: String,
    value: JsonPrimitive,
) = update(UserSettings.ENTITY, settings.id, settings.updatedAt, field to value)

class UserSettingsSyncSpec :
    FunSpec({
        test("the first login creates the settings") {
            withServer {
                val user = newUser()
                val settings = user.settings().single()

                settings.id shouldBe user.userId
                settings.owner shouldBe user.owner
                settings.dueSoonWindowDays shouldBe 30
            }
        }

        test("several first requests at the same time create the settings once") {
            val sync = SyncService(TestDatabase.shared, listOf(UserSettingsSync()), { emptySet() })
            val accounts = Accounts(TestDatabase.shared, MembershipSync(), sync)
            val identity = TokenIdentity("issuer", Ids.new(), "climber", email = null, roles = emptySet())

            val user = coroutineScope { List(8) { async { accounts.signIn(identity) } }.awaitAll() }.distinct().single()

            sync.pull(OwnerRef.user(user.userId), since = 0, limit = 10).changes shouldHaveSize 1
        }

        test("the settings can be changed, and the change can be pulled") {
            withServer {
                val user = newUser()
                val before = user.pull()
                val settings = user.settings().single()

                user.push(change(settings, "dueSoonWindowDays", JsonPrimitive(14))).single().result shouldBe
                    MutationStatus.APPLIED

                val news = user.pull(since = before.next)
                news.next shouldBeGreaterThan before.next
                news.changes
                    .records(UserSettings.ENTITY, UserSettings.serializer())
                    .single()
                    .dueSoonWindowDays shouldBe 14
            }
        }

        test("settings stay when the name of the user changes") {
            val sync = SyncService(TestDatabase.shared, listOf(UserSettingsSync()), { emptySet() })
            val accounts = Accounts(TestDatabase.shared, MembershipSync(), sync)
            val identity = TokenIdentity("issuer", Ids.new(), "anna", email = null, roles = emptySet())
            val owner = OwnerRef.user(accounts.signIn(identity).userId)
            val before = sync.pull(owner, since = 0, limit = 10).changes

            accounts.signIn(identity.copy(username = "anna.b"))

            sync.pull(owner, since = 0, limit = 10).changes shouldBe before
        }

        test("values that make no sense are refused") {
            withServer {
                val user = newUser()
                val settings = user.settings().single()

                listOf(
                    "dueSoonWindowDays" to JsonPrimitive(-1),
                    "dueSoonWindowDays" to JsonPrimitive(366),
                    "timezone" to JsonPrimitive("Europe/Atlantis"),
                    "locale" to JsonPrimitive("xx"),
                ).forEach { (field, value) ->
                    user.push(change(settings, field, value)).single().reason shouldBe RejectionReason.INVALID_PAYLOAD
                }
                user.push(change(settings, "timezone", JsonPrimitive("Europe/Berlin"))).single().result shouldBe
                    MutationStatus.APPLIED
            }
        }

        test("nobody can create or delete settings, or change those of others") {
            withServer {
                val (user, other) = newUser() to newUser()
                val settings = user.settings().single()
                val second = settings.copy(id = Ids.new())
                val creation =
                    Mutation(
                        mutationId = Ids.new(),
                        entity = UserSettings.ENTITY.name,
                        op = MutationOp.CREATE,
                        recordId = second.id,
                        payload = RecordPatch.createPayload(UserSettings.ENTITY, UserSettings.serializer(), second),
                    )

                user.push(creation).single().reason shouldBe RejectionReason.FORBIDDEN
                user.push(delete(UserSettings.ENTITY, settings.id)).single().reason shouldBe RejectionReason.FORBIDDEN
                val foreign = other.push(change(settings, "dueSoonWindowDays", JsonPrimitive(7))).single()
                foreign.reason shouldBe RejectionReason.FORBIDDEN
                foreign.current shouldBe null
                user.settings() shouldBe listOf(settings)
            }
        }

        test("users from before get their settings when the server is updated") {
            val url = TestDatabase.create("without_settings")
            Flyway
                .configure()
                .dataSource(url, null, null)
                .target("7")
                .load()
                .migrate()
            val (id, subject) = Ids.new() to Ids.new()
            TestDatabase.execute(
                url,
                "INSERT INTO users (id, issuer, subject, username) " +
                    "VALUES ('$id', '${TestIssuer.url}', '$subject', 'a')",
            )
            GearDatabase.open(url).use { database ->
                val owner = OwnerRef.user(id)
                val sync = SyncService(database, listOf(UserSettingsSync()), { emptySet() })
                val settings = sync.pull(owner, since = 0, limit = 10).changes
                settings.records(UserSettings.ENTITY, UserSettings.serializer()).single().run {
                    this.owner shouldBe owner
                    dueSoonWindowDays shouldBe 30
                    timezone shouldBe "UTC"
                    locale shouldBe "en"
                }

                // Now a server of the previous version adds a user, for example during an update.
                TestDatabase.execute(url, "DELETE FROM user_settings")
                sync.pull(owner, since = 0, limit = 10).changes.shouldBeEmpty()
                val identity = TokenIdentity(TestIssuer.url, subject, "a", email = null, roles = emptySet())
                Accounts(database, MembershipSync(), sync).signIn(identity).userId shouldBe id
                sync.pull(owner, since = 0, limit = 10).changes shouldHaveSize 1
            }
        }
    })

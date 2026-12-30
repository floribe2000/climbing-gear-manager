package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.TestDevice
import com.floribe2000.climbinggear.client.testUser
import com.floribe2000.climbinggear.client.userSettings
import com.floribe2000.climbinggear.contract.account.UserSettings
import com.floribe2000.climbinggear.core.sync.MutationOp
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonPrimitive

class UserSettingsSyncSpec :
    FunSpec({
        lateinit var server: FakeServer
        lateinit var phone: TestDevice

        suspend fun TestDevice.dueSoonWindow() = settings.dueSoonWindowDays.first()

        beforeTest {
            server = FakeServer()
            phone = TestDevice(server)
        }
        afterTest { phone.close() }

        test("before the first synchronisation the default applies, and nothing can be changed") {
            phone.settings.update { it.copy(dueSoonWindowDays = 7) }

            phone.dueSoonWindow() shouldBe 30
            phone.pending() shouldBe 0
        }

        test("a change reaches the server and another device") {
            server.put(userSettings())
            phone.sync()

            phone.settings.update { it.copy(dueSoonWindowDays = 7) }
            phone.dueSoonWindow() shouldBe 7
            phone.sync()

            val mutation = server.pushed.single().single()
            mutation.entity shouldBe UserSettings.ENTITY.name
            mutation.op shouldBe MutationOp.UPDATE
            mutation.recordId shouldBe testUser.id
            mutation.payload shouldBe mapOf("dueSoonWindowDays" to JsonPrimitive(7))
            TestDevice(server).use { browser ->
                browser.sync()
                browser.dueSoonWindow() shouldBe 7
            }
        }

        test("choosing the same value again sends nothing") {
            server.put(userSettings())
            phone.sync()

            phone.settings.update { it.copy(dueSoonWindowDays = 30) }

            phone.pending() shouldBe 0
        }

        test("the settings stay when the user leaves a club") {
            server.put(userSettings(dueSoonWindowDays = 60))
            server.addClub("club")
            server.join("club")
            phone.sync()

            server.leave("club")
            phone.sync()

            phone.dueSoonWindow() shouldBe 60
        }
    })

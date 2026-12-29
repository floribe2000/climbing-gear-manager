package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.account.api.AuthSession
import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.core.sync.SyncProblem
import com.floribe2000.climbinggear.contract.account.MeResponse
import com.floribe2000.climbinggear.contract.account.UserInfo
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow

private val anna = UserInfo(id = "u1", username = "anna")

private class FakeSession :
    AuthSession,
    UserUpdates {
    override val state = MutableStateFlow<AuthState>(AuthState.SignedIn(anna))

    override suspend fun login() = Unit

    override suspend fun logout() = Unit

    override fun onUserLoaded(user: UserInfo) {
        state.value = AuthState.SignedIn(user)
    }
}

class AccountGateSpec :
    FunSpec({
        test("an app that is too old may not synchronise") {
            val session = FakeSession()

            suspend fun check(versionCode: Int?) =
                AccountGate(session, session, versionCode) { MeResponse(anna, minClientVersion = 10) }.check()

            check(versionCode = 9) shouldBe SyncProblem.UPDATE_REQUIRED
            check(versionCode = 10) shouldBe null
            check(versionCode = null) shouldBe null
        }

        test("the server is asked once, and again after the session had expired") {
            val session = FakeSession()
            var calls = 0
            val gate =
                AccountGate(session, session, versionCode = null) {
                    calls++
                    MeResponse(anna, minClientVersion = 0)
                }

            gate.check()
            gate.check()
            calls shouldBe 1

            session.state.value = AuthState.SignedIn(anna, sessionExpired = true)
            gate.check()
            calls shouldBe 2
            session.state.value shouldBe AuthState.SignedIn(anna)
        }
    })

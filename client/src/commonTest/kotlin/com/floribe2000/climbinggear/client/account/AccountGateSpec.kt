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
                AccountGate(anna, session, session, versionCode) { MeResponse(anna, minClientVersion = 10) }.check()

            check(versionCode = 9) shouldBe SyncProblem.UPDATE_REQUIRED
            check(versionCode = 10) shouldBe null
            check(versionCode = null) shouldBe null
        }

        test("nothing is synchronised if the server answers for somebody else") {
            val session = FakeSession()
            val ben = UserInfo(id = "u2", username = "ben")
            val gate = AccountGate(anna, session, session, versionCode = 1) { MeResponse(ben, minClientVersion = 0) }

            gate.check() shouldBe SyncProblem.SIGNED_OUT
            gate.check() shouldBe SyncProblem.SIGNED_OUT

            session.state.value shouldBe AuthState.SignedIn(ben)
        }

        test("the web app notices at once that somebody else signed in from another tab") {
            val session = FakeSession()
            var user = anna
            val gate =
                AccountGate(anna, session, session, versionCode = null) { MeResponse(user, minClientVersion = 0) }
            gate.check() shouldBe null

            user = UserInfo(id = "u2", username = "ben")

            gate.check() shouldBe SyncProblem.SIGNED_OUT
        }

        test("the server is asked once, and again after the session had expired") {
            val session = FakeSession()
            var calls = 0
            val gate =
                AccountGate(anna, session, session, versionCode = 1) {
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

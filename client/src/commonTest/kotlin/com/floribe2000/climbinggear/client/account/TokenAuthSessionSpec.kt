package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.account.api.LoginProblem
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.contract.account.UserInfo
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private val anna = UserInfo(id = "u1", username = "anna")

private class FakeIdentityProvider(
    var token: String? = null,
    var loginResult: LoginResult = LoginResult.SUCCESS,
    var interrupted: LoginResult? = null,
    var renewal: Renewal = Renewal.Unavailable,
) : IdentityProvider {
    var logins = 0

    override suspend fun accessToken() = token

    override suspend fun login(): LoginResult {
        logins++
        if (loginResult == LoginResult.SUCCESS) token = "new"
        return loginResult
    }

    override suspend fun resumeLogin(): LoginResult? = interrupted.also { if (it == LoginResult.SUCCESS) token = "new" }

    override suspend fun renewAccessToken(rejected: String) = renewal

    override suspend fun logout() {
        token = null
    }
}

private class FakeUserStore(
    var user: UserInfo? = null,
) : UserStore {
    override fun load() = user

    override fun save(user: UserInfo) {
        this.user = user
    }

    override fun clear() {
        user = null
    }
}

class TokenAuthSessionSpec :
    FunSpec({
        test("the app starts without a network if somebody was signed in") {
            val session =
                TokenAuthSession(FakeIdentityProvider(token = "old"), FakeUserStore(anna)) {
                    throw ApiException.Unreachable()
                }

            session.start()

            session.state.value shouldBe AuthState.SignedIn(anna)
        }

        test("nobody is signed in on a new device") {
            val session = TokenAuthSession(FakeIdentityProvider(), FakeUserStore()) { anna }

            session.start()

            session.state.value shouldBe AuthState.SignedOut()
        }

        test("a login loads and remembers the user") {
            val store = FakeUserStore()
            val session = TokenAuthSession(FakeIdentityProvider(), store) { anna }
            session.start()

            session.login()

            session.state.value shouldBe AuthState.SignedIn(anna)
            store.user shouldBe anna
        }

        test("a login that was interrupted by the system is finished at the next start") {
            val provider = FakeIdentityProvider(interrupted = LoginResult.SUCCESS)
            val session = TokenAuthSession(provider, FakeUserStore()) { anna }

            session.start()

            session.state.value shouldBe AuthState.SignedIn(anna)
        }

        test("a cancelled login is not a problem, a failed one is") {
            val provider = FakeIdentityProvider(loginResult = LoginResult.CANCELLED)
            val session = TokenAuthSession(provider, FakeUserStore()) { anna }
            session.start()

            session.login()
            session.state.value shouldBe AuthState.SignedOut()

            provider.loginResult = LoginResult.UNREACHABLE
            session.login()
            session.state.value shouldBe AuthState.SignedOut(LoginProblem.UNREACHABLE)
        }

        test("if only the server was unreachable, trying again does not open the browser again") {
            val provider = FakeIdentityProvider()
            var online = false
            val session =
                TokenAuthSession(provider, FakeUserStore()) { if (online) anna else throw ApiException.Unreachable() }
            session.start()

            session.login()
            session.state.value shouldBe AuthState.SignedOut(LoginProblem.UNREACHABLE)
            online = true
            session.login()

            session.state.value shouldBe AuthState.SignedIn(anna)
            provider.logins shouldBe 1
        }

        test("a missing network does not end the session, the login server does") {
            val provider = FakeIdentityProvider(token = "old")
            val session = TokenAuthSession(provider, FakeUserStore(anna)) { anna }
            session.start()

            shouldThrow<ApiException.Unreachable> { session.renewAccessToken("old") }
            session.state.value shouldBe AuthState.SignedIn(anna)

            provider.renewal = Renewal.SessionEnded
            session.renewAccessToken("old") shouldBe null
            session.state.value shouldBe AuthState.SignedOut(LoginProblem.SESSION_EXPIRED)
            provider.token shouldBe null
        }

        test("if the server refuses a fresh token, the user stays signed in and is asked for a new login") {
            val session = TokenAuthSession(FakeIdentityProvider(token = "old"), FakeUserStore(anna)) { anna }
            session.start()

            session.onUnauthorized()
            session.state.value shouldBe AuthState.SignedIn(anna, sessionExpired = true)

            session.login()
            session.state.value shouldBe AuthState.SignedIn(anna)
        }

        test("a failed end of an interrupted login does not hide the data on the device") {
            val provider = FakeIdentityProvider(token = "old", interrupted = LoginResult.UNREACHABLE)
            val session = TokenAuthSession(provider, FakeUserStore(anna)) { anna }

            session.start()

            session.state.value shouldBe AuthState.SignedIn(anna)
        }

        test("if somebody else signs in after the session has expired, the app changes to that user") {
            val store = FakeUserStore(anna)
            val ben = UserInfo(id = "u2", username = "ben")
            val session = TokenAuthSession(FakeIdentityProvider(token = "old"), store) { ben }
            session.start()
            session.onUnauthorized()

            session.onUserLoaded(ben)

            session.state.value shouldBe AuthState.SignedIn(ben)
            store.user shouldBe ben
        }

        test("a late answer does not sign anybody in after signing out") {
            val session = TokenAuthSession(FakeIdentityProvider(token = "old"), FakeUserStore(anna)) { anna }
            session.start()
            session.logout()

            session.onUserLoaded(anna)

            session.state.value shouldBe AuthState.SignedOut()
        }

        test("signing out forgets the user and the tokens") {
            val provider = FakeIdentityProvider(token = "old")
            val store = FakeUserStore(anna)
            val session = TokenAuthSession(provider, store) { anna }
            session.start()

            session.logout()

            session.state.value shouldBe AuthState.SignedOut()
            store.user shouldBe null
            provider.token shouldBe null
        }
    })

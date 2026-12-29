package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.client.account.api.AuthState
import com.floribe2000.climbinggear.client.account.api.LoginProblem
import com.floribe2000.climbinggear.client.core.net.ApiException
import com.floribe2000.climbinggear.contract.account.UserInfo
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private val anna = UserInfo(id = "u1", username = "anna")

private class FakeLocation : BrowserLocation {
    var visited: String? = null
    var reloads = 0

    override val href = "https://gear.example.org/app/#items"
    override val origin = "https://gear.example.org"

    override fun navigateTo(url: String) {
        visited = url
    }

    override fun reload() {
        reloads++
    }
}

class ProxyAuthSessionSpec :
    FunSpec({
        val location = FakeLocation()

        fun session(fetchUser: suspend () -> UserInfo) =
            ProxyAuthSession(location, "https://auth.example.org/realms/gear", fetchUser)

        test("the proxy has already signed the user in") {
            val session = session { anna }

            session.start()

            session.state.value shouldBe AuthState.SignedIn(anna)
        }

        test("without a session the login button leads to the proxy and back to the same page") {
            val session = session { throw ApiException.Unauthorized() }
            session.start()
            session.state.value shouldBe AuthState.SignedOut()

            session.login()

            location.visited shouldBe "/oauth2/start?rd=https%3A%2F%2Fgear.example.org%2Fapp%2F%23items"
        }

        test("an unreachable server is not mistaken for a missing session") {
            val session = session { throw ApiException.Unreachable() }

            session.start()

            session.state.value shouldBe AuthState.SignedOut(LoginProblem.UNREACHABLE)
        }

        test("an expired session keeps the user visible until the next login") {
            val session = session { anna }
            session.start()

            session.onUnauthorized()
            session.state.value shouldBe AuthState.SignedIn(anna, sessionExpired = true)

            session.onUserLoaded(anna)
            session.state.value shouldBe AuthState.SignedIn(anna)
        }

        test("if another user signed in from another tab, the page is loaded again") {
            val session = session { anna }
            session.start()

            session.onUserLoaded(UserInfo(id = "u2", username = "ben"))

            location.reloads shouldBe 1
            session.state.value shouldBe AuthState.SignedIn(anna)
        }

        test("signing out ends the session of the proxy and of Keycloak") {
            session { anna }.logout()

            location.visited shouldBe
                "/oauth2/sign_out?rd=https%3A%2F%2Fauth.example.org%2Frealms%2Fgear%2Fprotocol%2Fopenid-connect%2F" +
                "logout%3Fclient_id%3Dgear-web%26post_logout_redirect_uri%3Dhttps%253A%252F%252Fgear.example.org%252F"
        }
    })

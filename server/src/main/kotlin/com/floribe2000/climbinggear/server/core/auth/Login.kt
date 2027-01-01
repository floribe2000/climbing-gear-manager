package com.floribe2000.climbinggear.server.core.auth

import com.auth0.jwt.interfaces.Payload
import com.floribe2000.climbinggear.core.ownership.Principal
import com.floribe2000.climbinggear.server.core.logging.USER_ID_FIELD
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.util.AttributeKey
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext
import org.slf4j.MDC

/** What an access token says about the person. Contains personal data: never log it. */
data class TokenIdentity(
    val issuer: String,
    val subject: String,
    val username: String,
    val email: String?,
    val roles: Set<String>,
)

/** Finds out which user of this server a token belongs to. */
interface UserDirectory {
    /** Creates the user on the first visit. */
    suspend fun signIn(identity: TokenIdentity): Principal
}

/** The person behind the current request. */
class SignedInUser(
    val principal: Principal,
    val identity: TokenIdentity,
)

private const val PROVIDER = "keycloak"
private const val CLOCK_SKEW_SECONDS = 10L

private val directoryKey = AttributeKey<UserDirectory>("UserDirectory")
private val userKey = AttributeKey<SignedInUser>("SignedInUser")

/**
 * Accepts access tokens of the Keycloak realm [issuer] that are meant for [audience]. This is the only way to sign in:
 * Android sends its own token, and for browsers oauth2-proxy adds the token of the session.
 */
fun Application.installLogin(
    issuer: String,
    audience: String,
    users: UserDirectory,
) {
    attributes[directoryKey] = users
    val keys = SigningKeys.ofRealm(issuer)

    install(Authentication) {
        jwt(PROVIDER) {
            verifier(keys, issuer) {
                withAudience(audience)
                acceptLeeway(CLOCK_SKEW_SECONDS)
            }
            // No database access here: Ktor would turn a failure into "not signed in".
            validate { credential -> credential.payload.toIdentity(issuer) }
        }
    }
}

private fun Payload.toIdentity(issuer: String): TokenIdentity? =
    subject?.takeIf { it.isNotBlank() }?.let { subject ->
        val roles = getClaim("realm_access").asMap()?.get("roles") as? List<*>
        TokenIdentity(
            issuer = issuer,
            subject = subject,
            username = getClaim("preferred_username").asString() ?: subject,
            email = getClaim("email").asString(),
            roles = roles.orEmpty().filterIsInstance<String>().toSet(),
        )
    }

/** Routes that need a login. Their handlers use [asSignedInUser]. */
fun Route.signedIn(build: Route.() -> Unit) {
    authenticate(PROVIDER, build = build)
}

/** Runs [block] for the user who sent this request. Log messages written inside carry the user's id. */
suspend fun ApplicationCall.asSignedInUser(block: suspend (SignedInUser) -> Unit) {
    val identity = checkNotNull(principal<TokenIdentity>()) { "The route is not inside signedIn { }" }
    val user = SignedInUser(application.attributes[directoryKey].signIn(identity), identity)
    attributes[userKey] = user
    val logFields = MDC.getCopyOfContextMap().orEmpty() + (USER_ID_FIELD to user.principal.userId)
    withContext(MDCContext(logFields)) { block(user) }
}

/** Like [asSignedInUser], but answers with status 403 if the user [may] not do this. */
suspend fun ApplicationCall.asPermittedUser(
    may: (Principal) -> Boolean,
    block: suspend (Principal) -> Unit,
) = asSignedInUser { user ->
    if (may(user.principal)) block(user.principal) else respond(HttpStatusCode.Forbidden)
}

val ApplicationCall.signedInUserId: String?
    get() = attributes.getOrNull(userKey)?.principal?.userId

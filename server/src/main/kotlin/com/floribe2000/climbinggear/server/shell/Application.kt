package com.floribe2000.climbinggear.server.shell

import com.floribe2000.climbinggear.core.GearJson
import com.floribe2000.climbinggear.server.account.Accounts
import com.floribe2000.climbinggear.server.account.UserSettingsSync
import com.floribe2000.climbinggear.server.account.accountRoutes
import com.floribe2000.climbinggear.server.clubs.ClubAdministration
import com.floribe2000.climbinggear.server.clubs.ClubSync
import com.floribe2000.climbinggear.server.clubs.MembershipSync
import com.floribe2000.climbinggear.server.clubs.clubRoutes
import com.floribe2000.climbinggear.server.core.JsonOnlyWrites
import com.floribe2000.climbinggear.server.core.ServerConfig
import com.floribe2000.climbinggear.server.core.auth.installLogin
import com.floribe2000.climbinggear.server.core.auth.signedIn
import com.floribe2000.climbinggear.server.core.database.GearDatabase
import com.floribe2000.climbinggear.server.core.healthRoutes
import com.floribe2000.climbinggear.server.core.installErrorResponses
import com.floribe2000.climbinggear.server.core.logging.installRequestLogging
import com.floribe2000.climbinggear.server.core.sync.SyncService
import com.floribe2000.climbinggear.server.core.sync.syncRoutes
import com.floribe2000.climbinggear.server.core.webApp
import com.floribe2000.climbinggear.server.export.exportRoutes
import com.floribe2000.climbinggear.server.gearconfig.GearConfigAdministration
import com.floribe2000.climbinggear.server.gearconfig.MaterialSync
import com.floribe2000.climbinggear.server.gearconfig.QuestionSync
import com.floribe2000.climbinggear.server.gearconfig.gearConfigRoutes
import com.floribe2000.climbinggear.server.inspections.InspectionSync
import com.floribe2000.climbinggear.server.inspections.SessionSync
import com.floribe2000.climbinggear.server.inventory.GearItemSync
import com.floribe2000.climbinggear.server.inventory.KitSync
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.bodylimit.RequestBodyLimit
import io.ktor.server.plugins.conditionalheaders.ConditionalHeaders
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing

/** Enough for a full push with long notes. A larger one is refused, and the client has to split it. */
private const val MAX_BODY_BYTES = 16L * 1024 * 1024

fun main() {
    val config = ServerConfig.fromEnvironment(System.getenv())
    GearDatabase.open(config.databaseUrl).use { database ->
        embeddedServer(Netty, port = config.port) { gearServer(config, database) }.start(wait = true)
    }
}

/** Composition root of the server: the only place that knows every slice. */
fun Application.gearServer(
    config: ServerConfig,
    database: GearDatabase,
) {
    val materials = MaterialSync()
    val items = GearItemSync(materials)
    val inspections = InspectionSync(items)
    val clubs = ClubSync()
    val memberships = MembershipSync()
    val handlers =
        listOf(
            materials,
            QuestionSync(),
            items,
            KitSync(),
            inspections,
            SessionSync(items),
            clubs,
            memberships,
            UserSettingsSync(),
        )
    val sync = SyncService(database, handlers, memberships::clubsOf)
    val accounts = Accounts(database, memberships, sync)

    installRequestLogging()
    installErrorResponses()
    install(JsonOnlyWrites)
    install(RequestBodyLimit) { bodyLimit { MAX_BODY_BYTES } }
    install(ContentNegotiation) { json(GearJson) }
    install(ConditionalHeaders)
    installLogin(config.oidcIssuer, config.oidcAudience, accounts)

    routing {
        healthRoutes(database::isReachable)
        config.webRoot?.let { webApp(it) }
        signedIn {
            accountRoutes(accounts)
            clubRoutes(ClubAdministration(database, sync, accounts))
            gearConfigRoutes(GearConfigAdministration(sync))
            syncRoutes(sync)
            exportRoutes(sync)
        }
    }
}

package com.floribe2000.climbinggear.server.core.logging

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import co.touchlab.kermit.Severity
import com.floribe2000.climbinggear.contract.account.AccountApi
import com.floribe2000.climbinggear.contract.inventory.GearItem
import com.floribe2000.climbinggear.core.Ids
import com.floribe2000.climbinggear.server.TestIssuer
import com.floribe2000.climbinggear.server.create
import com.floribe2000.climbinggear.server.newUser
import com.floribe2000.climbinggear.server.update
import com.floribe2000.climbinggear.server.withServer
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.JsonPrimitive
import org.slf4j.LoggerFactory
import org.slf4j.MDC

class LoggingSpec :
    FunSpec({
        fun logbackLogger(name: String) = LoggerFactory.getLogger(name) as Logger

        /** Collects what is logged while [block] runs. */
        suspend fun recorded(block: suspend () -> Unit): List<ILoggingEvent> {
            val root = logbackLogger(Logger.ROOT_LOGGER_NAME)
            val appender = ListAppender<ILoggingEvent>().apply { start() }
            root.addAppender(appender)
            try {
                block()
            } finally {
                root.detachAppender(appender)
            }
            return appender.list.toList()
        }

        test("severities map to the levels of SLF4J, and errors keep their cause") {
            val name = "test.severities"
            logbackLogger(name).level = Level.TRACE
            val cause = IllegalStateException("x")
            val events =
                recorded { Severity.entries.forEach { Slf4jLogWriter().log(it, "message", name, cause) } }

            events.map { it.level } shouldBe
                listOf(Level.TRACE, Level.DEBUG, Level.INFO, Level.WARN, Level.ERROR, Level.ERROR)
            events.forEach { it.throwableProxy.message shouldBe "x" }
        }

        test("messages below the level are not even built") {
            logbackLogger("test.lazy").level = Level.INFO
            var built = false
            logger("test.lazy").d {
                built = true
                "message"
            }
            built shouldBe false
        }

        test("log lines carry the ids of request and user, but nothing personal") {
            val events =
                recorded {
                    withServer {
                        val user = newUser()
                        val item = user.newItem().copy(notes = "top secret")
                        user.push(
                            create(item),
                            update(
                                GearItem.ENTITY,
                                item.id,
                                null,
                                "tagId" to JsonPrimitive("bad tag"),
                            ),
                        )
                    }
                }

            val aboutPush = events.filter { it.formattedMessage.startsWith("Push") }
            aboutPush.shouldNotBeEmpty()
            aboutPush.forEach {
                Ids.isValid(it.mdcPropertyMap["userId"].orEmpty()) shouldBe true
                Ids.isValid(it.mdcPropertyMap["callId"].orEmpty()) shouldBe true
            }
            val everything = events.joinToString("\n") { "${it.formattedMessage} ${it.mdcPropertyMap}" }
            for (secret in listOf("top secret", "bad tag", "my secret", "climber", "example.org", "eyJ")) {
                everything shouldNotContain secret
            }
            MDC.getCopyOfContextMap().orEmpty() shouldBe emptyMap()
        }

        test("the id of a request comes from the client if it is harmless") {
            withServer {
                val token = TestIssuer.token(Ids.new())

                suspend fun idFor(sent: String) =
                    client
                        .get(AccountApi.ME_PATH) {
                            bearerAuth(token)
                            header(HttpHeaders.XRequestId, sent)
                        }.headers[HttpHeaders.XRequestId]
                        .orEmpty()

                idFor("sync-42") shouldBe "sync-42"
                Ids.isValid(idFor("""a"} {"level":"ERROR""")) shouldBe true
            }
        }
    })

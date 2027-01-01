package com.floribe2000.climbinggear.client.core.sync

import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.client.TestDevice
import com.floribe2000.climbinggear.client.gearItem
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Runs in real time, because the database does not know the virtual time of the test dispatcher. */
class SyncEngineSpec :
    FunSpec({
        val policy = SyncPolicy(onlineOnly = true, writeDelay = 10.milliseconds, longestRetryDelay = 5.minutes)

        suspend fun withEngine(
            policy: SyncPolicy,
            server: FakeServer = FakeServer(),
            gate: SyncGate = SyncGate { null },
            networkAvailable: Flow<Boolean> = emptyFlow(),
            test: suspend (SyncEngine, TestDevice, FakeServer) -> Unit,
        ) = TestDevice(server).use { device ->
            val job = Job()
            val scope = CoroutineScope(job + Dispatchers.Default)
            try {
                test(
                    SyncEngine(device.synchronizer, device.syncDao, gate, policy, networkAvailable, scope),
                    device,
                    server,
                )
            } finally {
                job.cancelAndJoin()
            }
        }

        test("it synchronises at the start and after every change") {
            withEngine(policy) { engine, device, server ->
                eventually(5.seconds) { engine.state.value.syncedAt shouldNotBe null }

                device.inventory.add(listOf(gearItem("i1")))

                eventually(5.seconds) {
                    server.item("i1") shouldNotBe null
                    engine.state.value.pendingChanges shouldBe 0
                }
            }
        }

        test("waiting for a synchronisation ends after the next attempt, also if it fails") {
            withEngine(policy) { engine, device, server ->
                engine.sync()
                device.syncDao
                    .observeState()
                    .first()
                    ?.syncedAt shouldNotBe null

                server.isOnline = false
                engine.sync()
                engine.sync()
                server.isOnline = true
                server.put(gearItem("i1"))
                engine.sync()
                device.items().size shouldBe 1
            }
        }

        test("without a connection the browser does not allow changes, but the phone does") {
            val server = FakeServer().apply { isOnline = false }

            withEngine(policy, server) { engine, _, _ ->
                eventually(5.seconds) { engine.state.value.problem shouldBe SyncProblem.OFFLINE }
                engine.canEdit.value shouldBe false

                server.isOnline = true
                engine.requestSync()

                eventually(5.seconds) { engine.canEdit.value shouldBe true }
            }
            server.isOnline = false
            withEngine(policy.copy(onlineOnly = false), server) { engine, _, _ ->
                eventually(5.seconds) { engine.state.value.problem shouldBe SyncProblem.OFFLINE }
                engine.canEdit.value shouldBe true
            }
        }

        test("it tries again as soon as the network is back") {
            val server = FakeServer().apply { isOnline = false }
            val network = MutableStateFlow(false)

            withEngine(policy, server, networkAvailable = network) { engine, _, _ ->
                eventually(5.seconds) { engine.state.value.problem shouldBe SyncProblem.OFFLINE }

                server.isOnline = true
                network.value = true

                // Sooner than the first retry after a failure.
                eventually(3.seconds) { engine.state.value.problem shouldBe null }
            }
        }

        test("losing the network counts at once, before the next attempt fails") {
            val network = MutableStateFlow(true)
            withEngine(policy, networkAvailable = network) { engine, _, server ->
                eventually(5.seconds) { engine.canEdit.value shouldBe true }

                // A second synchronisation may still be waiting. It must not reach the server without a network.
                server.isOnline = false
                network.value = false

                eventually(1.seconds) { engine.canEdit.value shouldBe false }
                engine.state.value.problem shouldBe SyncProblem.OFFLINE
            }
        }

        test("a synchronisation that was already running does not hide that the network is lost") {
            val network = MutableStateFlow(true)
            val answerIsHeld = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val server = FakeServer()
            withEngine(policy, server, networkAvailable = network) { engine, _, _ ->
                eventually(5.seconds) {
                    engine.canEdit.value shouldBe true
                    engine.state.value.isSyncing shouldBe false
                }
                server.beforeAnswer = {
                    answerIsHeld.complete(Unit)
                    release.await()
                }
                engine.requestSync()
                answerIsHeld.await()

                network.value = false
                eventually(5.seconds) { engine.state.value.problem shouldBe SyncProblem.OFFLINE }
                release.complete(Unit)

                eventually(5.seconds) { engine.state.value.isSyncing shouldBe false }
                engine.state.value.problem shouldBe SyncProblem.OFFLINE
                engine.canEdit.value shouldBe false
            }
        }

        test("an app that is too old does not send anything") {
            withEngine(policy, gate = { SyncProblem.UPDATE_REQUIRED }) { engine, device, server ->
                device.inventory.add(listOf(gearItem("i1")))

                eventually(5.seconds) { engine.state.value.problem shouldBe SyncProblem.UPDATE_REQUIRED }

                server.pushed shouldBe emptyList()
                server.pulledSince shouldBe emptyList()
            }
        }
    })

package com.floribe2000.climbinggear.client.clubs

import com.floribe2000.climbinggear.client.FakeServer
import com.floribe2000.climbinggear.contract.clubs.ClubDetails
import com.floribe2000.climbinggear.contract.clubs.ClubsApi
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds

class ClubAdminViewModelSpec :
    FunSpec({
        lateinit var server: FakeServer
        lateinit var scope: CoroutineScope
        val syncs = AtomicInteger()

        beforeTest {
            server = FakeServer()
            server.addClub("club")
            server.changeClub("club", "Alpine club", "u1", "u2")
            scope = CoroutineScope(Dispatchers.Default.limitedParallelism(1))
            syncs.set(0)
        }
        afterTest { scope.cancel() }

        fun viewModel() = ClubAdminViewModel(ClubAdminClient(server.api), { syncs.incrementAndGet() }, scope)

        suspend fun ClubAdminViewModel.open(): ClubAdminViewModel {
            eventually(5.seconds) { state.clubs.shouldNotBeNull() }
            edit(state.clubs.orEmpty().single { it.id == "club" })
            return this
        }

        suspend fun ClubAdminViewModel.awaitSaved() = eventually(5.seconds) { state.isSaving shouldBe false }

        /** Holds the answer to the change back until the returned one is completed. */
        fun holdSaving(): CompletableDeferred<Unit> {
            val permission = CompletableDeferred<Unit>()
            server.beforeAnswer = { path -> if (path == "${ClubsApi.ADMIN_CLUBS_PATH}/club") permission.await() }
            return permission
        }

        test("the clubs can be loaded again after a failure") {
            server.isOnline = false
            val viewModel = viewModel()
            eventually(5.seconds) { viewModel.state.hasLoadingFailed shouldBe true }

            server.isOnline = true
            viewModel.load()

            eventually(5.seconds) {
                viewModel.state.clubs
                    .orEmpty()
                    .map { it.name } shouldContainExactly listOf("Alpine club")
            }
            viewModel.state.hasLoadingFailed shouldBe false
        }

        test("what another admin has changed in the meantime stays") {
            val viewModel = viewModel().open()
            server.changeClub("club", "Climbing club", "u1", "u2", "u3")

            viewModel.change { it.toggle("u1").toggle("u4") }
            viewModel.save()

            eventually(5.seconds) { viewModel.state.draft.shouldBeNull() }
            server.club("club") shouldBe ClubDetails("club", "Climbing club", setOf("u2", "u3", "u4"))
            syncs.get() shouldBe 1
            eventually(5.seconds) { viewModel.state.clubs shouldBe listOf(server.club("club")) }
        }

        test("nothing is sent if nothing was changed") {
            val viewModel = viewModel().open()
            server.changeClub("club", "Climbing club")

            viewModel.save()

            viewModel.state.draft.shouldBeNull()
            eventually(5.seconds) { viewModel.state.clubs shouldBe listOf(server.club("club")) }
            syncs.get() shouldBe 0
        }

        test("a failed attempt keeps what was entered") {
            val viewModel = viewModel().open()
            viewModel.change { it.copy(name = "Climbing club") }
            server.isOnline = false
            viewModel.save()
            eventually(5.seconds) { viewModel.state.draft?.hasFailed shouldBe true }
            viewModel.state.draft?.name shouldBe "Climbing club"

            server.isOnline = true
            viewModel.save()

            eventually(5.seconds) { viewModel.state.draft.shouldBeNull() }
            server.club("club")?.name shouldBe "Climbing club"
        }

        test("what is entered while saving is kept and can be saved next") {
            val viewModel = viewModel().open()
            val permission = holdSaving()
            viewModel.change { it.copy(name = "Climbing club") }
            viewModel.save()
            eventually(5.seconds) { server.club("club")?.name shouldBe "Climbing club" }
            viewModel.change { it.toggle("u2") }
            permission.complete(Unit)
            viewModel.awaitSaved()

            eventually(5.seconds) {
                viewModel.state.draft
                    ?.original
                    ?.name shouldBe "Climbing club"
            }
            viewModel.save()

            eventually(5.seconds) { viewModel.state.draft.shouldBeNull() }
            server.club("club") shouldBe ClubDetails("club", "Climbing club", setOf("u1"))
        }

        test("another club that was opened while saving stays open") {
            val viewModel = viewModel().open()
            val permission = holdSaving()
            viewModel.change { it.copy(name = "Climbing club") }
            viewModel.save()
            viewModel.close()
            viewModel.create()
            permission.complete(Unit)
            viewModel.awaitSaved()

            viewModel.state.draft
                ?.isNew shouldBe true
            viewModel.state.draft
                ?.hasFailed shouldBe false
        }
    })

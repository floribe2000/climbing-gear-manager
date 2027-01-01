package com.floribe2000.climbinggear.client.core.sync

import co.touchlab.kermit.Logger
import com.floribe2000.climbinggear.client.core.database.SyncDao
import com.floribe2000.climbinggear.client.core.net.ApiException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val log = Logger.withTag("sync")

/**
 * How the platform wants to synchronise.
 *
 * @property onlineOnly nothing may be edited while the server cannot be reached, because nothing is stored on the
 * device. True in the browser.
 * @property writeDelay how long to wait for further changes before sending them
 * @property longestRetryDelay upper limit for the growing pause between failed attempts
 */
data class SyncPolicy(
    val onlineOnly: Boolean,
    val writeDelay: Duration,
    val longestRetryDelay: Duration,
) {
    companion object {
        val offlineCapable = SyncPolicy(onlineOnly = false, writeDelay = 5.seconds, longestRetryDelay = 5.minutes)
        val onlineOnly = SyncPolicy(onlineOnly = true, writeDelay = Duration.ZERO, longestRetryDelay = 30.seconds)
    }
}

/** Asked before synchronising. Lets the account slice stop an app that is too old. */
fun interface SyncGate {
    /** Returns a problem that forbids synchronising, or null. */
    suspend fun check(): SyncProblem?
}

/**
 * Decides when to synchronise and reports how it went.
 *
 * It synchronises at the start, after local changes, when the network returns, when asked to, and again after a
 * failure. All of that happens in one coroutine, so there is never more than one synchronisation at a time.
 *
 * @param networkAvailable emits whenever the network state changes
 */
class SyncEngine(
    private val synchronizer: Synchronizer,
    private val dao: SyncDao,
    private val gate: SyncGate,
    private val policy: SyncPolicy,
    private val networkAvailable: Flow<Boolean>,
    scope: CoroutineScope,
) {
    /**
     * @property networkLosses how often the network was lost so far
     * @property attempts how many synchronisations have ended so far, successful or not
     */
    private data class Progress(
        val isSyncing: Boolean = false,
        val problem: SyncProblem? = null,
        val networkLosses: Int = 0,
        val attempts: Int = 0,
    )

    private val requests = Channel<Unit>(Channel.CONFLATED)
    private val progress = MutableStateFlow(Progress())
    private val noticeEvents = MutableSharedFlow<SyncNotice>(extraBufferCapacity = SyncNotice.entries.size)

    val notices: SharedFlow<SyncNotice> = noticeEvents.asSharedFlow()

    val state: StateFlow<SyncState> =
        combine(
            progress,
            dao.pendingCount(),
            dao.deadLetterCount(),
            dao.observeState(),
        ) { progress, pendingChanges, rejectedChanges, stored ->
            SyncState(
                isSyncing = progress.isSyncing,
                problem = progress.problem,
                pendingChanges = pendingChanges,
                syncedAt = stored?.syncedAt,
                rejectedChanges = rejectedChanges,
            )
        }.stateIn(scope, SharingStarted.Eagerly, SyncState())

    /** Whether the user may change something right now. */
    val canEdit: StateFlow<Boolean> =
        state
            .map { !policy.onlineOnly || (it.hasSynced && it.problem == null) }
            .stateIn(scope, SharingStarted.Eagerly, !policy.onlineOnly)

    init {
        scope.launch { run() }
    }

    /** Synchronises as soon as possible, also if the last attempt has just failed. */
    fun requestSync() {
        requests.trySend(Unit)
    }

    /** Like [requestSync], but returns after an attempt that started now has ended, whether it worked or not. */
    suspend fun sync() {
        val before = progress.value
        // The one that is running may have asked the server already.
        val enough = before.attempts + if (before.isSyncing) 2 else 1
        requestSync()
        progress.first { it.attempts >= enough }
    }

    private suspend fun run(): Unit =
        coroutineScope {
            launch { syncAfterChanges() }
            launch { networkAvailable.collect(::onNetworkChanged) }
            requestSync()
            var failures = 0
            while (true) {
                if (failures ==
                    0
                ) {
                    requests.receive()
                } else {
                    withTimeoutOrNull(retryDelay(failures)) { requests.receive() }
                }
                failures = if (syncOnce()) 0 else failures + 1
            }
        }

    private fun onNetworkChanged(isAvailable: Boolean) {
        // Losing the network is a problem right away and not only at the next attempt. Otherwise the browser app would
        // accept a change that it can neither send nor store.
        if (isAvailable) {
            requestSync()
        } else {
            progress.update { it.copy(problem = SyncProblem.OFFLINE, networkLosses = it.networkLosses + 1) }
        }
    }

    private suspend fun syncAfterChanges() {
        var newest = 0L
        dao.newestPosition().collectLatest { position ->
            if (position == null || position <= newest) return@collectLatest
            delay(policy.writeDelay)
            newest = position
            requestSync()
        }
    }

    /**
     * Returns whether there is nothing to repeat.
     *
     * An unexpected failure, for example a full disk, must not end the app: the user could not even read the list then.
     */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun syncOnce(): Boolean {
        val lossesBefore = progress.updateAndGet { it.copy(isSyncing = true) }.networkLosses
        val ownProblem =
            try {
                gate.check() ?: run {
                    synchronizer.sync(notify = noticeEvents::emit)
                    null
                }
            } catch (failure: ApiException) {
                log.w { "Synchronisation failed: ${failure.message}" }
                failure.toProblem()
            } catch (failure: Exception) {
                currentCoroutineContext().ensureActive()
                // Without the message, because it could quote stored data.
                log.e { "Synchronisation failed unexpectedly: ${failure::class.simpleName}" }
                SyncProblem.FAILED
            }
        val problem =
            progress
                .updateAndGet {
                    // Success says nothing about the connection if the network was lost in the meantime.
                    val lostMeanwhile = SyncProblem.OFFLINE.takeIf { _ -> it.networkLosses != lossesBefore }
                    it.copy(
                        isSyncing = false,
                        problem = ownProblem ?: lostMeanwhile,
                        attempts = it.attempts + 1,
                    )
                }.problem
        return problem == null || problem == SyncProblem.UPDATE_REQUIRED
    }

    private fun ApiException.toProblem() =
        when (this) {
            is ApiException.Unreachable -> SyncProblem.OFFLINE
            is ApiException.Unauthorized -> SyncProblem.SIGNED_OUT
            is ApiException.Failed -> SyncProblem.FAILED
        }

    private fun retryDelay(failures: Int): Duration =
        (firstRetryDelay * (1 shl (failures - 1).coerceAtMost(MAX_DOUBLINGS))).coerceAtMost(policy.longestRetryDelay)

    private companion object {
        val firstRetryDelay = 5.seconds
        const val MAX_DOUBLINGS = 10
    }
}

/** Waits until [record] exists. Until then [onMissing] is told whether it is missing or may still arrive. */
suspend fun <T : Any> SyncEngine.firstOf(
    record: Flow<T?>,
    onMissing: (Boolean) -> Unit,
): T =
    combine(record, state) { found, sync -> found to (found == null && !sync.isFirstSync) }
        .onEach { (_, isMissing) -> onMissing(isMissing) }
        .mapNotNull { (found) -> found }
        .first()

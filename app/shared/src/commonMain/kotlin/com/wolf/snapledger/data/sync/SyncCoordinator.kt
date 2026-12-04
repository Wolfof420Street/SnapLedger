/*
 * Copyright (c) 2026 Bill Odida
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.wolf.snapledger.data.sync

import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.sync.PairingConfigStore
import com.wolf.snapledger.domain.sync.SyncClient
import com.wolf.snapledger.domain.sync.SyncEventType
import com.wolf.snapledger.domain.sync.SyncFailure
import com.wolf.snapledger.domain.sync.SyncReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/**
 * Lifecycle state of the application-scoped [SyncCoordinator].
 */
sealed interface CoordinatorState {
    /** No desktop host pairing payload is currently saved. */
    data object NotPaired : CoordinatorState

    /**
     * Paired and waiting for local edits or remote WebSocket events.
     *
     * @property lastReport Most recent completed [SyncReport], if any.
     * @property lastSyncedAtEpochMs UTC epoch milliseconds of the last completed sync.
     */
    data class Idle(
        val lastReport: SyncReport? = null,
        val lastSyncedAtEpochMs: Long? = null,
    ) : CoordinatorState

    /** A bidirectional sync exchange is currently in flight. */
    data object Syncing : CoordinatorState

    /**
     * Most recent sync attempt failed with [failure].
     *
     * @property failure Typed [SyncFailure] describing the error.
     */
    data class Failed(
        val failure: SyncFailure,
    ) : CoordinatorState
}

/**
 * App-scoped coordinator managing single-flight coalesced syncs and WebSocket event listening
 * on spoke devices. No-op on hub platforms (`lanHubGateway.isHubSupported == true`).
 */
class SyncCoordinator(
    private val pairingConfigStore: PairingConfigStore,
    private val syncClient: SyncClient,
    private val lanHubGateway: LanHubGateway,
    private val clock: Clock,
    private val dispatcher: CoroutineDispatcher,
) {
    private val _state = MutableStateFlow<CoordinatorState>(CoordinatorState.NotPaired)
    private val _isLiveConnected = MutableStateFlow(false)
    private val syncMutex = Mutex()
    private val dirtyMutex = Mutex()
    private var isSyncRunning = false
    private var isDirty = false
    private var coordinatorScope: CoroutineScope? = null
    private var observerJob: Job? = null

    /** Observable synchronization coordinator state. */
    val state: StateFlow<CoordinatorState> = _state.asStateFlow()

    /** Whether the live WebSocket event stream to the paired desktop host is currently open. */
    val isLiveConnected: StateFlow<Boolean> = _isLiveConnected.asStateFlow()

    /**
     * Starts observing saved pairing configuration and remote WebSocket events.
     * No-op on hub platforms.
     */
    fun start() {
        if (lanHubGateway.isHubSupported) return
        if (observerJob?.isActive == true) return

        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        coordinatorScope = scope
        observerJob =
            scope.launch {
                launch {
                    syncClient.isLiveConnected.collect { connected ->
                        _isLiveConnected.value = connected
                    }
                }
                pairingConfigStore.observePairingPayload().collectLatest { payload ->
                    handlePairingChange(payload)
                }
            }
    }

    /**
     * Stops background pairing observation and WebSocket event collection.
     */
    fun stop() {
        observerJob?.cancel()
        observerJob = null
        coordinatorScope?.cancel()
        coordinatorScope = null
        _isLiveConnected.value = false
    }

    /**
     * Requests a single-flight sync. If a sync is already running, marks dirty so exactly
     * one follow-up sync runs immediately after the current one finishes.
     */
    suspend fun requestSync() {
        if (lanHubGateway.isHubSupported) return

        val shouldStart =
            dirtyMutex.withLock {
                if (isSyncRunning) {
                    isDirty = true
                    false
                } else {
                    isSyncRunning = true
                    true
                }
            }
        if (!shouldStart) return

        try {
            runCoalescedSyncLoop()
        } finally {
            dirtyMutex.withLock {
                isSyncRunning = false
                isDirty = false
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun handlePairingChange(payload: PairingPayload?) {
        if (payload == null) {
            _isLiveConnected.value = false
            _state.value = CoordinatorState.NotPaired
            return
        }
        requestSync()
        try {
            syncClient.observeRemoteEvents(payload).collect { event ->
                if (event.type == SyncEventType.ENTRIES_UPDATED) {
                    requestSync()
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: SyncFailure) {
            _state.value = CoordinatorState.Failed(failure)
        } catch (throwable: Throwable) {
            _state.value =
                CoordinatorState.Failed(
                    SyncFailure.Unreachable(throwable.message ?: "Event stream closed", throwable),
                )
        }
    }

    private suspend fun runCoalescedSyncLoop() {
        var keepRunning = true
        while (keepRunning) {
            executeSingleSync()
            keepRunning =
                dirtyMutex.withLock {
                    if (isDirty) {
                        isDirty = false
                        true
                    } else {
                        false
                    }
                }
        }
    }

    private suspend fun executeSingleSync() {
        syncMutex.withLock {
            val payload = pairingConfigStore.observePairingPayload().first()
            if (payload == null) {
                _state.value = CoordinatorState.NotPaired
                return
            }
            _state.value = CoordinatorState.Syncing
            val result = syncClient.syncOnce(payload)
            _state.value =
                result.fold(
                    onSuccess = { report ->
                        CoordinatorState.Idle(
                            lastReport = report,
                            lastSyncedAtEpochMs = clock.now().toEpochMilliseconds(),
                        )
                    },
                    onFailure = { error ->
                        val failure =
                            (error as? SyncFailure)
                                ?: SyncFailure.Unreachable(error.message ?: "Sync failed", error)
                        CoordinatorState.Failed(failure)
                    },
                )
        }
    }
}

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
import com.wolf.snapledger.domain.sync.HealthResponse
import com.wolf.snapledger.domain.sync.PairingConfigStore
import com.wolf.snapledger.domain.sync.SyncClient
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.domain.sync.SyncEventType
import com.wolf.snapledger.domain.sync.SyncFailure
import com.wolf.snapledger.domain.sync.SyncReport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Instant

class SyncCoordinatorTest {
    private val payload = PairingPayload("192.168.1.10", 8765, "ABCD-2345", "Desktop")

    @Test
    fun when_no_pairing_payload_then_state_is_not_paired() =
        runTest {
            val store = FakePairingConfigStore(null)
            val client = FakeSyncClient()
            val coordinator =
                SyncCoordinator(store, client, UnsupportedLanHubGateway(), FakeClock(), Dispatchers.Unconfined)

            coordinator.start()
            assertIs<CoordinatorState.NotPaired>(coordinator.state.value)
            coordinator.stop()
        }

    @Test
    fun when_paired_and_remote_event_arrives_then_runs_initial_and_event_sync() =
        runTest {
            val store = FakePairingConfigStore(payload)
            val client = FakeSyncClient()
            val coordinator =
                SyncCoordinator(store, client, UnsupportedLanHubGateway(), FakeClock(), Dispatchers.Unconfined)

            coordinator.start()
            assertEquals(1, client.syncCount)
            assertIs<CoordinatorState.Idle>(coordinator.state.value)

            client.events.emit(SyncEvent(SyncEventType.ENTRIES_UPDATED, 2_000L))
            assertEquals(2, client.syncCount)
            coordinator.stop()
        }

    @Test
    fun when_request_sync_called_concurrently_then_coalesces_to_single_follow_up_run() =
        runTest {
            val store = FakePairingConfigStore(payload)
            val gate = CompletableDeferred<Unit>()
            val client = FakeSyncClient(firstSyncGate = gate)
            val coordinator =
                SyncCoordinator(store, client, UnsupportedLanHubGateway(), FakeClock(), Dispatchers.Unconfined)

            val first = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { coordinator.requestSync() }
            val second = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { coordinator.requestSync() }
            val third = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { coordinator.requestSync() }
            gate.complete(Unit)
            first.await()
            second.await()
            third.await()

            assertEquals(2, client.syncCount)
        }

    @Test
    fun when_sync_fails_then_transitions_to_failed_state() =
        runTest {
            val store = FakePairingConfigStore(payload)
            val client = FakeSyncClient(nextResult = Result.failure(SyncFailure.Unauthorized()))
            val coordinator =
                SyncCoordinator(store, client, UnsupportedLanHubGateway(), FakeClock(), Dispatchers.Unconfined)

            coordinator.requestSync()
            val failed = assertIs<CoordinatorState.Failed>(coordinator.state.value)
            assertIs<SyncFailure.Unauthorized>(failed.failure)
        }

    @Test
    fun when_running_on_hub_then_start_and_request_sync_are_no_ops() =
        runTest {
            val store = FakePairingConfigStore(payload)
            val client = FakeSyncClient()
            val hubGateway = FakeHubGateway()
            val coordinator = SyncCoordinator(store, client, hubGateway, FakeClock(), Dispatchers.Unconfined)

            coordinator.start()
            coordinator.requestSync()
            assertEquals(0, client.syncCount)
            coordinator.stop()
        }

    private class FakePairingConfigStore(
        initial: PairingPayload?,
    ) : PairingConfigStore {
        private val flow = MutableStateFlow(initial)

        override fun observePairingPayload(): Flow<PairingPayload?> = flow

        override suspend fun savePairingPayload(payload: PairingPayload): Result<Unit> {
            flow.value = payload
            return Result.success(Unit)
        }

        override suspend fun clearPairingPayload(): Result<Unit> {
            flow.value = null
            return Result.success(Unit)
        }
    }

    private class FakeSyncClient(
        private val firstSyncGate: CompletableDeferred<Unit>? = null,
        var nextResult: Result<SyncReport> = Result.success(SyncReport(0, 0, 0)),
    ) : SyncClient {
        var syncCount = 0
        val events = MutableSharedFlow<SyncEvent>()

        override suspend fun testConnection(payload: PairingPayload): Result<HealthResponse> =
            Result.success(HealthResponse("Desktop", 0, 1))

        override suspend fun syncOnce(payload: PairingPayload): Result<SyncReport> {
            val current = ++syncCount
            if (current == 1 && firstSyncGate != null) {
                firstSyncGate.await()
            }
            return nextResult
        }

        override fun observeRemoteEvents(payload: PairingPayload): Flow<SyncEvent> = events
    }

    private class FakeHubGateway : LanHubGateway {
        override val isHubSupported: Boolean = true
        override val state: StateFlow<LanHubState> = MutableStateFlow<LanHubState>(LanHubState.Stopped).asStateFlow()

        override suspend fun start(port: Int) = Unit

        override fun stop() = Unit

        override suspend fun regenerateToken() = Unit

        override fun notifyEntriesChanged() = Unit
    }

    private class FakeClock : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(9_000L)
    }
}

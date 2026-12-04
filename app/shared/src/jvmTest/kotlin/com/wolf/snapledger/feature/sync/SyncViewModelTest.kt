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
package com.wolf.snapledger.feature.sync

import com.wolf.snapledger.data.sync.DiscoveredLanHub
import com.wolf.snapledger.data.sync.LanHubDiscovery
import com.wolf.snapledger.data.sync.LanHubGateway
import com.wolf.snapledger.data.sync.LanHubState
import com.wolf.snapledger.data.sync.SyncCoordinator
import com.wolf.snapledger.data.sync.UnsupportedLanHubGateway
import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.sync.HealthResponse
import com.wolf.snapledger.domain.sync.PairingCode
import com.wolf.snapledger.domain.sync.PairingConfigStore
import com.wolf.snapledger.domain.sync.SyncClient
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.domain.sync.SyncFailure
import com.wolf.snapledger.domain.sync.SyncReport
import com.wolf.snapledger.domain.util.IdGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SyncViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private val fakeClock = FakeClock()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun when_controlling_hub_then_start_regenerate_and_stop_update_state() {
        val hub = FakeHubGateway()
        val vm = createViewModel(hub, FakeSyncClient(), FakePairingStore())

        vm.onStartHub()
        assertIs<LanHubState.Running>(vm.uiState.value.hubState)

        vm.onRegenerateToken()
        assertEquals("NEW-TOKN", (vm.uiState.value.hubState as LanHubState.Running).payload.sessionToken)

        vm.onStopHub()
        assertIs<LanHubState.Stopped>(vm.uiState.value.hubState)
    }

    @Test
    fun when_pasting_pairing_code_and_testing_unauthorized_or_locked_out_then_maps_errors() {
        val client = FakeSyncClient()
        val vm = createViewModel(FakeHubGateway(isHubSupported = false), client, FakePairingStore())
        val code = PairingCode.encode(PairingPayload("192.168.1.25", 8765, "ABCD-2345", "OfficePC"))

        vm.onPairingCodeInput(code)
        assertEquals("192.168.1.25", vm.uiState.value.hostInput)
        assertEquals("8765", vm.uiState.value.portInput)
        assertEquals("ABCD-2345", vm.uiState.value.tokenInput)

        client.healthResult = Result.failure(SyncFailure.Unauthorized())
        vm.onTestConnection()
        assertEquals(SyncUiError.UNAUTHORIZED, vm.uiState.value.error)

        client.healthResult = Result.failure(SyncFailure.LockedOut(60L))
        vm.onTestConnection()
        assertEquals(SyncUiError.LOCKED_OUT, vm.uiState.value.error)

        client.healthResult = Result.failure(SyncFailure.IncompatibleProtocol(2, 1))
        vm.onTestConnection()
        assertEquals(SyncUiError.INCOMPATIBLE_PROTOCOL, vm.uiState.value.error)

        client.healthResult = Result.failure(SyncFailure.ServerError(500, "err"))
        vm.onTestConnection()
        assertEquals(SyncUiError.SERVER_ERROR, vm.uiState.value.error)

        vm.onPairingCodeInput("garbage")
        assertEquals(SyncUiError.INVALID_PAIRING_CODE, vm.uiState.value.error)

        vm.onPortChange("99999")
        vm.onTestConnection()
        assertEquals(SyncUiError.INVALID_PORT, vm.uiState.value.error)
    }

    @Test
    fun when_saving_and_clearing_pairing_then_updates_store_and_state() =
        runTest {
            val store = FakePairingStore()
            val vm = createViewModel(FakeHubGateway(isHubSupported = false), FakeSyncClient(), store)

            vm.onHostChange("10.0.2.2")
            vm.onPortChange("8765")
            vm.onTokenChange("WXYZ-6789")
            vm.onDesktopNameChange("MyDesktop")
            vm.onSaveAndSync()

            val saved = store.observePairingPayload().first()
            assertEquals("10.0.2.2", saved?.hostIp)
            assertEquals("WXYZ-6789", saved?.sessionToken)
            assertEquals("MyDesktop", saved?.desktopName)

            vm.onClearPairing()
            assertEquals(null, store.observePairingPayload().first())
        }

    private fun createViewModel(
        hub: LanHubGateway,
        client: SyncClient,
        store: PairingConfigStore,
    ): SyncViewModel {
        val coordinator = SyncCoordinator(store, client, hub, fakeClock, testDispatcher)
        return SyncViewModel(hub, coordinator, store, client, IdGenerator { "id-1" }, fakeClock)
    }

    private class FakeClock : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(2_000L)
    }

    private class FakePairingStore : PairingConfigStore {
        private val flow = MutableStateFlow<PairingPayload?>(null)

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

    @Test
    fun when_selecting_discovered_hub_then_populates_host_port_name_without_touching_token() {
        val discovered = DiscoveredLanHub("Studio Mac", "192.168.1.99", 8765, 1_000L)
        val coordinator =
            SyncCoordinator(FakePairingStore(), FakeSyncClient(), UnsupportedLanHubGateway(), fakeClock, testDispatcher)
        val vm =
            SyncViewModel(
                lanHubGateway = UnsupportedLanHubGateway(),
                syncCoordinator = coordinator,
                pairingConfigStore = FakePairingStore(),
                syncClient = FakeSyncClient(),
                idGenerator = IdGenerator { "s1" },
                clock = fakeClock,
                lanHubDiscovery = LanHubDiscovery { flowOf(listOf(discovered)) },
            )

        assertEquals(listOf(discovered), vm.uiState.value.discoveredHubs)
        vm.onSelectDiscoveredHub(discovered)
        assertEquals("192.168.1.99", vm.uiState.value.hostInput)
        assertEquals("8765", vm.uiState.value.portInput)
        assertEquals("Studio Mac", vm.uiState.value.desktopNameInput)
        assertEquals("", vm.uiState.value.tokenInput)
    }

    private class FakeSyncClient : SyncClient {
        var healthResult: Result<HealthResponse> = Result.success(HealthResponse("Hub", 0, 1))

        override suspend fun testConnection(payload: PairingPayload) = healthResult

        override suspend fun syncOnce(payload: PairingPayload) = Result.success(SyncReport(0, 0, 0))

        override fun observeRemoteEvents(payload: PairingPayload): Flow<SyncEvent> = MutableSharedFlow()
    }

    private class FakeHubGateway(
        override val isHubSupported: Boolean = true,
    ) : LanHubGateway {
        private val _state = MutableStateFlow<LanHubState>(LanHubState.Stopped)
        override val state: StateFlow<LanHubState> = _state.asStateFlow()

        override suspend fun start(port: Int) {
            _state.value = LanHubState.Running(PairingPayload("127.0.0.1", 8765, "INIT-TOKN", "Hub"))
        }

        override fun stop() {
            _state.value = LanHubState.Stopped
        }

        override suspend fun regenerateToken() {
            _state.value = LanHubState.Running(PairingPayload("127.0.0.1", 8765, "NEW-TOKN", "Hub"))
        }

        override fun notifyEntriesChanged() = Unit
    }
}

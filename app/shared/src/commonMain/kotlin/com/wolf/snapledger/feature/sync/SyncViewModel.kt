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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wolf.snapledger.data.sync.CoordinatorState
import com.wolf.snapledger.data.sync.DiscoveredLanHub
import com.wolf.snapledger.data.sync.LanHubDiscovery
import com.wolf.snapledger.data.sync.LanHubGateway
import com.wolf.snapledger.data.sync.LanHubState
import com.wolf.snapledger.data.sync.SyncCoordinator
import com.wolf.snapledger.domain.sync.PairingCode
import com.wolf.snapledger.domain.sync.PairingConfigStore
import com.wolf.snapledger.domain.sync.SyncClient
import com.wolf.snapledger.domain.util.IdGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * ViewModel coordinating Desktop Hub lifecycle controls and Spoke pairing/sync actions.
 */
class SyncViewModel(
    private val lanHubGateway: LanHubGateway,
    private val syncCoordinator: SyncCoordinator,
    private val pairingConfigStore: PairingConfigStore,
    private val syncClient: SyncClient,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val lanHubDiscovery: LanHubDiscovery = LanHubDiscovery { emptyFlow() },
) : ViewModel() {
    private val _uiState =
        MutableStateFlow(
            SyncUiState(
                isHubSupported = lanHubGateway.isHubSupported,
                hubState = lanHubGateway.state.value,
                coordinatorState = syncCoordinator.state.value,
            ),
        )

    /** Observable UI state for the Sync screen. */
    val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            lanHubGateway.state.collect { hubState ->
                _uiState.update { it.copy(hubState = hubState) }
            }
        }
        viewModelScope.launch {
            syncCoordinator.state.collect { coordState ->
                _uiState.update { state ->
                    val report = (coordState as? CoordinatorState.Idle)?.lastReport ?: state.lastReport
                    val mappedError = (coordState as? CoordinatorState.Failed)?.failure?.toSyncUiError()
                    state.copy(
                        coordinatorState = coordState,
                        lastReport = report,
                        isSyncing = coordState is CoordinatorState.Syncing,
                        error = mappedError ?: state.error,
                    )
                }
            }
        }
        viewModelScope.launch {
            pairingConfigStore.observePairingPayload().collect { payload ->
                _uiState.update { state ->
                    if (payload != null && state.hostInput.isEmpty()) {
                        state.copy(
                            savedPayload = payload,
                            hostInput = payload.hostIp,
                            portInput = payload.port.toString(),
                            tokenInput = payload.sessionToken,
                            desktopNameInput = payload.desktopName,
                        )
                    } else {
                        state.copy(savedPayload = payload)
                    }
                }
            }
        }
        viewModelScope.launch {
            lanHubDiscovery.discoverHubs().collect { hubs ->
                _uiState.update { it.copy(discoveredHubs = hubs) }
            }
        }
    }

    /** Starts the Desktop LAN hub on the default port. */
    fun onStartHub() {
        viewModelScope.launch { lanHubGateway.start() }
    }

    /** Stops the Desktop LAN hub. */
    fun onStopHub() {
        lanHubGateway.stop()
    }

    /** Rotates the Desktop pairing token. */
    fun onRegenerateToken() {
        viewModelScope.launch { lanHubGateway.regenerateToken() }
    }

    /** Parses a pasted `snapledger://pair?...` string and populates manual fields. */
    fun onPairingCodeInput(raw: String) {
        _uiState.update { it.copy(pairingCodeInput = raw, error = null) }
        if (raw.isBlank()) return
        PairingCode.parse(raw).fold(
            onSuccess = { payload ->
                _uiState.update {
                    it.copy(
                        hostInput = payload.hostIp,
                        portInput = payload.port.toString(),
                        tokenInput = payload.sessionToken,
                        desktopNameInput = payload.desktopName,
                        error = null,
                    )
                }
            },
            onFailure = {
                _uiState.update { it.copy(error = SyncUiError.INVALID_PAIRING_CODE) }
            },
        )
    }

    /** Updates the manual host IP field. */
    fun onHostChange(host: String) {
        _uiState.update { it.copy(hostInput = host, error = null) }
    }

    /** Updates the manual port field. */
    fun onPortChange(port: String) {
        _uiState.update { it.copy(portInput = port, error = null) }
    }

    /** Updates the manual session token field. */
    fun onTokenChange(token: String) {
        _uiState.update { it.copy(tokenInput = token, error = null) }
    }

    /** Updates the desktop host display name field. */
    fun onDesktopNameChange(name: String) {
        _uiState.update { it.copy(desktopNameInput = name, error = null) }
    }

    /** Populates host, port, and name from a discovered LAN hub while keeping token manual. */
    fun onSelectDiscoveredHub(hub: DiscoveredLanHub) {
        _uiState.update {
            it.copy(
                hostInput = hub.hostIp,
                portInput = hub.port.toString(),
                desktopNameInput = hub.desktopName,
                error = null,
            )
        }
    }

    /** Tests connectivity and protocol compatibility with the entered host details. */
    fun onTestConnection() {
        val validation = validatePairingInputs(_uiState.value)
        if (validation is PayloadValidationResult.Invalid) {
            _uiState.update { it.copy(error = validation.error) }
            return
        }
        val payload = (validation as PayloadValidationResult.Valid).payload
        _uiState.update { it.copy(isTesting = true, error = null, testConnectionHealth = null) }
        viewModelScope.launch {
            syncClient.testConnection(payload).fold(
                onSuccess = { health ->
                    _uiState.update { it.copy(isTesting = false, testConnectionHealth = health) }
                },
                onFailure = { throwable ->
                    _uiState.update { it.copy(isTesting = false, error = throwable.toSyncUiError()) }
                },
            )
        }
    }

    /** Persists the pairing payload and triggers a coalesced sync immediately. */
    fun onSaveAndSync() {
        val validation = validatePairingInputs(_uiState.value)
        if (validation is PayloadValidationResult.Invalid) {
            _uiState.update { it.copy(error = validation.error) }
            return
        }
        val payload = (validation as PayloadValidationResult.Valid).payload
        _uiState.update { it.copy(error = null, isSyncing = true) }
        viewModelScope.launch {
            pairingConfigStore.savePairingPayload(payload)
            syncCoordinator.requestSync()
            _uiState.update { it.copy(isSyncing = false) }
        }
    }

    /** Clears the saved pairing payload and resets test/error indicators. */
    fun onClearPairing() {
        viewModelScope.launch {
            pairingConfigStore.clearPairingPayload()
            _uiState.update {
                it.copy(
                    savedPayload = null,
                    testConnectionHealth = null,
                    lastReport = null,
                    error = null,
                )
            }
        }
    }

    /**
     * P2 demo helper: spins up a transient in-process spoke against `127.0.0.1` while the hub is
     * running and pushes one synthetic entry so single-machine judges can observe live LAN sync.
     */
    fun onSimulatePhoneSyncDemo() {
        val running = _uiState.value.hubState as? LanHubState.Running ?: return
        val demoPayload = running.payload.copy(hostIp = "127.0.0.1")
        _uiState.update { it.copy(isDemoSimulating = true, demoSyncSucceeded = false, error = null) }
        viewModelScope.launch {
            val result = runSimulatedPhoneSyncDemo(demoPayload, idGenerator, clock)
            _uiState.update {
                it.copy(
                    isDemoSimulating = false,
                    demoSyncSucceeded = result.isSuccess,
                    error = result.exceptionOrNull()?.toSyncUiError(),
                )
            }
        }
    }
}

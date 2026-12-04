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

import com.wolf.snapledger.data.sync.CoordinatorState
import com.wolf.snapledger.data.sync.DiscoveredLanHub
import com.wolf.snapledger.data.sync.LanHubState
import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.sync.HealthResponse
import com.wolf.snapledger.domain.sync.SyncReport

/**
 * Typed UI errors mapped from [com.wolf.snapledger.domain.sync.SyncFailure] and pairing validation.
 */
enum class SyncUiError {
    /** Host rejected the session token (HTTP 401). */
    UNAUTHORIZED,

    /** Host locked out this device after repeated auth failures (HTTP 429). */
    LOCKED_OUT,

    /** Host could not be reached on the network. */
    UNREACHABLE,

    /** Host protocol version is incompatible. */
    INCOMPATIBLE_PROTOCOL,

    /** Host returned an unexpected HTTP error. */
    SERVER_ERROR,

    /** Pasted pairing code could not be parsed. */
    INVALID_PAIRING_CODE,

    /** Port number is missing or out of range. */
    INVALID_PORT,
}

/**
 * UI state for the Sync screen (both Desktop Hub controls and Mobile Spoke pairing).
 *
 * @property isHubSupported Whether the current platform can host a LAN sync server.
 * @property hubState Current [LanHubState] on hub-capable platforms.
 * @property coordinatorState Current [CoordinatorState] on spoke platforms.
 * @property pairingCodeInput Raw pasted `snapledger://pair?...` input.
 * @property hostInput Manual host IP input.
 * @property portInput Manual TCP port input.
 * @property tokenInput Manual session token input.
 * @property desktopNameInput Manual desktop display name input.
 * @property savedPayload Currently persisted [PairingPayload], if paired.
 * @property discoveredHubs Nearby Desktop Sync Hubs discovered via unauthenticated UDP beacons.
 * @property testConnectionHealth Most recent [HealthResponse] from `Test Connection`.
 * @property lastReport Most recent [SyncReport] from a completed sync.
 * @property error Localized UI error to display, if any.
 * @property isTesting Whether a connection test is in flight.
 * @property isSyncing Whether a sync operation is in flight.
 * @property isDemoSimulating Whether the single-machine demo phone sync is running.
 * @property demoSyncSucceeded Whether the last demo phone sync succeeded.
 */
data class SyncUiState(
    val isHubSupported: Boolean = false,
    val hubState: LanHubState = LanHubState.Stopped,
    val coordinatorState: CoordinatorState = CoordinatorState.NotPaired,
    val pairingCodeInput: String = "",
    val hostInput: String = "",
    val portInput: String = DEFAULT_PORT_STRING,
    val tokenInput: String = "",
    val desktopNameInput: String = DEFAULT_DESKTOP_NAME,
    val savedPayload: PairingPayload? = null,
    val discoveredHubs: List<DiscoveredLanHub> = emptyList(),
    val testConnectionHealth: HealthResponse? = null,
    val lastReport: SyncReport? = null,
    val error: SyncUiError? = null,
    val isTesting: Boolean = false,
    val isSyncing: Boolean = false,
    val isDemoSimulating: Boolean = false,
    val demoSyncSucceeded: Boolean = false,
) {
    /** Default UI input constants for [SyncUiState]. */
    companion object {
        internal const val DEFAULT_PORT_STRING = "8765"
        internal const val DEFAULT_DESKTOP_NAME = "SnapLedger Desktop"
    }
}

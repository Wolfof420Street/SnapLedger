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
package com.wolf.snapledger.domain.sync

import com.wolf.snapledger.domain.model.PairingPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Client contract for pairing health checks, full-state Last-Write-Wins sync, and event streaming.
 */
interface SyncClient {
    /**
     * Verifies connectivity, authentication, and protocol compatibility with the paired desktop host.
     */
    suspend fun testConnection(payload: PairingPayload): Result<HealthResponse>

    /**
     * Performs a single bidirectional sync cycle: pushes pending local entries (including tombstones),
     * marks pushed entries synced via compare-and-set, and applies pulled hub entries via Last-Write-Wins.
     */
    suspend fun syncOnce(payload: PairingPayload): Result<SyncReport>

    /**
     * Streams real-time [SyncEvent] updates from the paired host while collected, reconnecting with
     * capped exponential backoff on transient failures and stopping on [SyncFailure.Unauthorized].
     */
    fun observeRemoteEvents(payload: PairingPayload): Flow<SyncEvent>

    /**
     * Emits whether the live WebSocket event stream to the paired host is currently connected.
     */
    val isLiveConnected: Flow<Boolean>
        get() = emptyFlow()
}

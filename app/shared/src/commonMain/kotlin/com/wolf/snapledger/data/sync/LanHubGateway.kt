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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lifecycle state of the local Desktop LAN synchronization hub.
 */
sealed interface LanHubState {
    /** Hub server is stopped and not listening on any port. */
    data object Stopped : LanHubState

    /** Hub server is running and advertising [payload]. */
    data class Running(
        val payload: PairingPayload,
    ) : LanHubState

    /** Hub server failed to start due to [reason]. */
    data class Failed(
        val reason: String,
    ) : LanHubState
}

/**
 * Platform-neutral abstraction over the Desktop LAN sync host.
 *
 * Desktop JVM binds [JvmLanHubGateway] (`isHubSupported = true`); Android and iOS bind
 * [UnsupportedLanHubGateway] (`isHubSupported = false`).
 */
interface LanHubGateway {
    /** Whether this platform supports hosting a LAN sync hub. */
    val isHubSupported: Boolean

    /** Observable lifecycle state of the LAN hub. */
    val state: StateFlow<LanHubState>

    /** Starts the LAN hub on [port] (opt-in; never auto-started). */
    suspend fun start(port: Int = DEFAULT_PORT)

    /** Stops the LAN hub and releases its listening port. */
    fun stop()

    /** Rotates the pairing session token while preserving the running server. */
    suspend fun regenerateToken()

    /** Notifies connected WebSocket peers that hub entries have changed. */
    fun notifyEntriesChanged()

    /** Default port constant for [LanHubGateway]. */
    companion object {
        /** Default TCP port for the LAN sync hub. */
        const val DEFAULT_PORT = 8765
    }
}

/**
 * No-op [LanHubGateway] used on spoke-only platforms (Android and iOS).
 */
class UnsupportedLanHubGateway : LanHubGateway {
    override val isHubSupported: Boolean = false
    override val state: StateFlow<LanHubState> = MutableStateFlow<LanHubState>(LanHubState.Stopped).asStateFlow()

    override suspend fun start(port: Int) = Unit

    override fun stop() = Unit

    override suspend fun regenerateToken() = Unit

    override fun notifyEntriesChanged() = Unit
}

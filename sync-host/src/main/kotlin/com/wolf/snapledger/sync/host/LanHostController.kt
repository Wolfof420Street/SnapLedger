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
package com.wolf.snapledger.sync.host

import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.repository.InMemoryReceiptImageStore
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.domain.sync.SyncEventType
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Clock

/**
 * Lifecycle states of the Desktop LAN synchronization host.
 */
sealed interface LanServerState {
    /** Server is not listening. */
    data object Stopped : LanServerState

    /** Server is active and advertising [payload]. */
    data class Running(
        val payload: PairingPayload,
    ) : LanServerState

    /** Server failed to bind or start due to [reason]. */
    data class Failed(
        val reason: String,
    ) : LanServerState
}

/**
 * Manages the embedded Ktor CIO LAN sync server lifecycle on Desktop JVM.
 *
 * Hub-originated entries on Desktop should be stored with `SyncStatus.SYNCED`.
 */
class LanHostController(
    private val repository: LedgerRepository,
    private val desktopName: String = defaultDesktopName(),
    private val addressResolver: LanAddressResolver = DefaultLanAddressResolver(),
    private val tokenGenerator: PairingTokenGenerator = PairingTokenGenerator(),
    private val clock: Clock = Clock.System,
    private val receiptImageStore: ReceiptImageStore = InMemoryReceiptImageStore(),
    private val beaconBroadcaster: LanBeaconBroadcaster = LanBeaconBroadcaster(),
) {
    private val _state = MutableStateFlow<LanServerState>(LanServerState.Stopped)
    private val eventBus =
        MutableSharedFlow<SyncEvent>(
            extraBufferCapacity = EVENT_BUS_CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    private val currentToken = AtomicReference(tokenGenerator.generate())
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private var boundHostIp: String = "127.0.0.1"
    private var boundPort: Int = DEFAULT_PORT

    /** Observable lifecycle state of the embedded LAN sync host. */
    val state: StateFlow<LanServerState> = _state.asStateFlow()

    /**
     * Starts the embedded Ktor CIO server bound to `0.0.0.0` on [port] (supports `0` for ephemeral).
     */
    @Suppress("TooGenericExceptionCaught")
    suspend fun start(port: Int = DEFAULT_PORT) {
        if (server != null) return
        try {
            val token = tokenGenerator.generate()
            currentToken.set(token)
            val engine =
                embeddedServer(CIO, port = port, host = BIND_ALL_INTERFACES) {
                    configureSnapLedgerSync(
                        repository = repository,
                        sessionTokenProvider = { currentToken.get() },
                        desktopName = desktopName,
                        eventBus = eventBus,
                        clock = clock,
                        receiptImageStore = receiptImageStore,
                    )
                }
            engine.start(wait = false)
            val resolvedPort =
                engine.engine
                    .resolvedConnectors()
                    .firstOrNull()
                    ?.port ?: port
            val hostIp = addressResolver.resolveBestIpv4()
            server = engine
            boundHostIp = hostIp
            boundPort = resolvedPort
            _state.value =
                LanServerState.Running(
                    PairingPayload(
                        hostIp = hostIp,
                        port = resolvedPort,
                        sessionToken = token,
                        desktopName = desktopName,
                    ),
                )
            beaconBroadcaster.start(desktopName = desktopName, port = resolvedPort)
        } catch (throwable: Throwable) {
            server = null
            _state.value = LanServerState.Failed(throwable.message ?: "Failed to start LAN server")
        }
    }

    /**
     * Stops the embedded LAN sync server and transitions [state] to [LanServerState.Stopped].
     */
    fun stop() {
        beaconBroadcaster.stop()
        server?.stop(gracePeriodMillis = STOP_GRACE_MS, timeoutMillis = STOP_TIMEOUT_MS)
        server = null
        _state.value = LanServerState.Stopped
    }

    /**
     * Rotates the ephemeral pairing token and updates [state] if the host is currently running.
     */
    fun regenerateToken() {
        val nextToken = tokenGenerator.generate()
        currentToken.set(nextToken)
        if (_state.value is LanServerState.Running) {
            _state.value =
                LanServerState.Running(
                    PairingPayload(
                        hostIp = boundHostIp,
                        port = boundPort,
                        sessionToken = nextToken,
                        desktopName = desktopName,
                    ),
                )
        }
    }

    /**
     * Broadcasts an [SyncEventType.ENTRIES_UPDATED] event to connected WebSocket peers.
     */
    fun notifyEntriesChanged() {
        eventBus.tryEmit(
            SyncEvent(
                type = SyncEventType.ENTRIES_UPDATED,
                timestampEpochMs = clock.now().toEpochMilliseconds(),
            ),
        )
    }

    /** Constants and defaults for [LanHostController]. */
    companion object {
        /** Default LAN sync TCP port. */
        const val DEFAULT_PORT = 8765
        private const val BIND_ALL_INTERFACES = "0.0.0.0"
        private const val EVENT_BUS_CAPACITY = 16
        private const val STOP_GRACE_MS = 200L
        private const val STOP_TIMEOUT_MS = 1_000L

        private fun defaultDesktopName(): String =
            runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("SnapLedger Desktop")
    }
}

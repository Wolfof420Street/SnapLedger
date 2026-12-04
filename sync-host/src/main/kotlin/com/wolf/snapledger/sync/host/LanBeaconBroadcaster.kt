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

import com.wolf.snapledger.domain.sync.LanBeaconPayload
import com.wolf.snapledger.domain.sync.SnapJson
import com.wolf.snapledger.domain.sync.SyncProtocol
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Broadcasts unauthenticated [LanBeaconPayload] UDP datagrams on port `8766` while the
 * Desktop Sync Hub is running. Never includes `sessionToken`.
 */
class LanBeaconBroadcaster(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val intervalMs: Long = DEFAULT_INTERVAL_MS,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var broadcastJob: Job? = null
    private var socket: DatagramSocket? = null

    /** Starts periodic UDP beacon broadcasts for [desktopName] and [port]. */
    fun start(
        desktopName: String,
        port: Int,
    ) {
        stop()
        val payload =
            LanBeaconPayload(
                desktopName = LanBeaconPayload.sanitizeDesktopName(desktopName),
                port = port,
                protocolVersion = SyncProtocol.PROTOCOL_VERSION,
            )
        val bytes = SnapJson.encodeToString(LanBeaconPayload.serializer(), payload).encodeToByteArray()
        if (bytes.size > LanBeaconPayload.MAX_BEACON_BYTES) return

        broadcastJob =
            scope.launch {
                val datagramSocket =
                    runCatching { DatagramSocket().apply { broadcast = true } }.getOrNull() ?: return@launch
                socket = datagramSocket
                val target = runCatching { InetAddress.getByName(BROADCAST_ADDRESS) }.getOrNull()
                try {
                    while (isActive && target != null) {
                        runCatching {
                            datagramSocket.send(
                                DatagramPacket(bytes, bytes.size, target, LanBeaconPayload.BEACON_PORT),
                            )
                        }
                        delay(intervalMs)
                    }
                } finally {
                    datagramSocket.close()
                    if (socket === datagramSocket) socket = null
                }
            }
    }

    /** Stops periodic UDP beacon broadcasts and closes the socket immediately. */
    fun stop() {
        broadcastJob?.cancel()
        broadcastJob = null
        socket?.close()
        socket = null
    }

    private companion object {
        const val BROADCAST_ADDRESS = "255.255.255.255"
        const val DEFAULT_INTERVAL_MS = 2_000L
    }
}

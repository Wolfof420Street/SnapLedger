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

import com.wolf.snapledger.domain.sync.LanBeaconPayload
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.SocketTimeoutException
import kotlin.time.Clock

/**
 * Android UDP [LanHubDiscovery] listening on [LanBeaconPayload.BEACON_PORT] (`8766`) and
 * closing the socket cleanly on cancellation.
 */
class UdpLanHubDiscovery(
    private val clock: Clock = Clock.System,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : LanHubDiscovery {
    override fun discoverHubs(): Flow<List<DiscoveredLanHub>> =
        flow {
            val socket =
                runCatching {
                    DatagramSocket(LanBeaconPayload.BEACON_PORT).apply {
                        reuseAddress = true
                        soTimeout = SOCKET_TIMEOUT_MS
                    }
                }.getOrNull() ?: return@flow

            val hubs = mutableMapOf<String, DiscoveredLanHub>()
            val buffer = ByteArray(LanBeaconPayload.MAX_BEACON_BYTES + 1)
            try {
                while (currentCoroutineContext().isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    val received =
                        try {
                            socket.receive(packet)
                            true
                        } catch (_: SocketTimeoutException) {
                            false
                        }
                    val now = clock.now().toEpochMilliseconds()
                    if (received) {
                        val raw = packet.data.copyOfRange(packet.offset, packet.offset + packet.length)
                        val sourceIp = packet.address?.hostAddress.orEmpty()
                        LanBeaconReceiverLogic.parseBeaconPacket(raw, sourceIp, now)?.let { hub ->
                            hubs["${hub.hostIp}:${hub.port}"] = hub
                        }
                    }
                    emit(LanBeaconReceiverLogic.pruneStaleHubs(hubs, now))
                }
            } finally {
                socket.close()
            }
        }.flowOn(ioDispatcher)

    private companion object {
        const val SOCKET_TIMEOUT_MS = 1_000
    }
}

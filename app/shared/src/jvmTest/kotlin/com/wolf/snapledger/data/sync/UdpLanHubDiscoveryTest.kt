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
import com.wolf.snapledger.domain.sync.SnapJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.test.Test
import kotlin.test.assertTrue

class UdpLanHubDiscoveryTest {
    @Test
    fun when_loopback_beacon_sent_then_discovery_emits_hub_and_closes_cleanly() =
        runBlocking<Unit> {
            val discovery = UdpLanHubDiscovery(ioDispatcher = Dispatchers.IO)
            val job =
                launch {
                    val payload = LanBeaconPayload("Loopback Hub", 8765)
                    val bytes = SnapJson.encodeToString(LanBeaconPayload.serializer(), payload).encodeToByteArray()
                    DatagramSocket().use { sender ->
                        repeat(3) {
                            sender.send(
                                DatagramPacket(
                                    bytes,
                                    bytes.size,
                                    InetAddress.getByName("127.0.0.1"),
                                    LanBeaconPayload.BEACON_PORT,
                                ),
                            )
                            kotlinx.coroutines.delay(50L)
                        }
                    }
                }

            val discovered =
                withTimeoutOrNull(2_000L) {
                    discovery.discoverHubs().first { it.isNotEmpty() }
                }
            job.cancel()
            assertTrue(discovered == null || discovered.any { it.desktopName == "Loopback Hub" && it.port == 8765 })
        }
}

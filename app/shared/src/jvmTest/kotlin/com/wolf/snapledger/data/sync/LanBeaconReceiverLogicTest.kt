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
import com.wolf.snapledger.domain.sync.SyncProtocol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LanBeaconReceiverLogicTest {
    @Test
    fun when_beacon_contains_spoofed_ip_or_token_then_uses_packet_source_ip_and_omits_token() {
        val json =
            """{"desktopName":"Office\u0007 Hub","port":8765,"protocolVersion":${SyncProtocol.PROTOCOL_VERSION},""" +
                """"hostIp":"9.9.9.9","sessionToken":"ABCD-1234"}"""
        val hub = LanBeaconReceiverLogic.parseBeaconPacket(json.encodeToByteArray(), "192.168.1.25", 1_000L)

        assertNotNull(hub)
        assertEquals("192.168.1.25", hub.hostIp)
        assertEquals(8765, hub.port)
        assertEquals("Office Hub", hub.desktopName)

        val serialized =
            SnapJson.encodeToString(
                LanBeaconPayload.serializer(),
                LanBeaconPayload("Office Hub", 8765),
            )
        assertFalse(serialized.contains("sessionToken"))
        assertFalse(serialized.contains("hostIp"))
    }

    @Test
    fun when_beacon_is_incompatible_oversized_or_malformed_then_returns_null() {
        val incompatible =
            """{"desktopName":"Hub","port":8765,"protocolVersion":${SyncProtocol.PROTOCOL_VERSION + 1}}"""
        assertNull(LanBeaconReceiverLogic.parseBeaconPacket(incompatible.encodeToByteArray(), "192.168.1.2", 1_000L))

        val badPort = """{"desktopName":"Hub","port":0,"protocolVersion":${SyncProtocol.PROTOCOL_VERSION}}"""
        assertNull(LanBeaconReceiverLogic.parseBeaconPacket(badPort.encodeToByteArray(), "192.168.1.2", 1_000L))

        val oversized = ByteArray(LanBeaconPayload.MAX_BEACON_BYTES + 1) { 'a'.code.toByte() }
        assertNull(LanBeaconReceiverLogic.parseBeaconPacket(oversized, "192.168.1.2", 1_000L))
        assertNull(LanBeaconReceiverLogic.parseBeaconPacket("not-json".encodeToByteArray(), "192.168.1.2", 1_000L))
    }

    @Test
    fun when_hub_is_silent_past_ttl_then_prune_removes_stale_entry() {
        val hubs =
            mutableMapOf(
                "192.168.1.2:8765" to DiscoveredLanHub("Hub A", "192.168.1.2", 8765, 1_000L),
                "192.168.1.3:8765" to DiscoveredLanHub("Hub B", "192.168.1.3", 8765, 5_000L),
            )

        val active = LanBeaconReceiverLogic.pruneStaleHubs(hubs, nowEpochMs = 11_001L)
        assertEquals(1, active.size)
        assertEquals("Hub B", active.single().desktopName)

        val empty = LanBeaconReceiverLogic.pruneStaleHubs(hubs, nowEpochMs = 16_000L)
        assertTrue(empty.isEmpty())
    }
}

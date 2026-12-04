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
import kotlinx.coroutines.flow.Flow

/**
 * Discovered Desktop Sync Hub entry derived from an unauthenticated UDP beacon.
 *
 * @property desktopName Sanitized desktop display name.
 * @property hostIp Source IPv4/IPv6 address derived strictly from the UDP packet sender.
 * @property port Bound sync port advertised by the hub.
 * @property lastSeenEpochMs Timestamp of the most recent valid beacon from this hub.
 */
data class DiscoveredLanHub(
    val desktopName: String,
    val hostIp: String,
    val port: Int,
    val lastSeenEpochMs: Long,
)

/**
 * Observes nearby Desktop Sync Hubs on the local network.
 */
fun interface LanHubDiscovery {
    /** Emits the current list of non-stale [DiscoveredLanHub] entries. */
    fun discoverHubs(): Flow<List<DiscoveredLanHub>>
}

/**
 * Pure validation and TTL-pruning logic for incoming [LanBeaconPayload] datagrams.
 */
object LanBeaconReceiverLogic {
    /** Default stale-hub expiration window in milliseconds (10 seconds). */
    const val DEFAULT_TTL_MS = 10_000L

    /**
     * Parses [rawBytes] from [sourceHostIp] at [nowEpochMs], returning `null` if oversized,
     * malformed, or incompatible with the current protocol version.
     */
    fun parseBeaconPacket(
        rawBytes: ByteArray,
        sourceHostIp: String,
        nowEpochMs: Long,
    ): DiscoveredLanHub? {
        val host = sourceHostIp.trim()
        val payload =
            if (rawBytes.isEmpty() || rawBytes.size > LanBeaconPayload.MAX_BEACON_BYTES || host.isEmpty()) {
                null
            } else {
                runCatching {
                    SnapJson.decodeFromString(LanBeaconPayload.serializer(), rawBytes.decodeToString())
                }.getOrNull()
            }

        return if (payload != null && payload.isValid()) {
            DiscoveredLanHub(
                desktopName = LanBeaconPayload.sanitizeDesktopName(payload.desktopName),
                hostIp = host,
                port = payload.port,
                lastSeenEpochMs = nowEpochMs,
            )
        } else {
            null
        }
    }

    /**
     * Removes hubs whose `lastSeenEpochMs` is older than [ttlMs] relative to [nowEpochMs].
     */
    fun pruneStaleHubs(
        hubs: MutableMap<String, DiscoveredLanHub>,
        nowEpochMs: Long,
        ttlMs: Long = DEFAULT_TTL_MS,
    ): List<DiscoveredLanHub> {
        val iterator = hubs.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowEpochMs - entry.value.lastSeenEpochMs > ttlMs) {
                iterator.remove()
            }
        }
        return hubs.values.sortedWith(compareBy<DiscoveredLanHub> { it.desktopName }.thenBy { it.hostIp })
    }
}

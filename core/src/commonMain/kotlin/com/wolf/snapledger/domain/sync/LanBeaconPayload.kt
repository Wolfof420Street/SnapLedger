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

import kotlinx.serialization.Serializable

/**
 * Unauthenticated UDP LAN discovery beacon broadcast by a running Desktop Sync Hub.
 *
 * Intentionally excludes `sessionToken` and `hostIp`; clients derive `hostIp` strictly from
 * the UDP packet source address and must still authenticate using the out-of-band pairing token.
 *
 * @property desktopName Human-readable hub display name.
 * @property port Bound HTTP/WebSocket sync port on the desktop host.
 * @property protocolVersion Sync protocol version advertised by the hub.
 */
@Serializable
data class LanBeaconPayload(
    val desktopName: String,
    val port: Int,
    val protocolVersion: Int = SyncProtocol.PROTOCOL_VERSION,
) {
    /** Returns `true` if [port] and [protocolVersion] are valid for pairing. */
    fun isValid(): Boolean = port in 1..MAX_PORT && protocolVersion == SyncProtocol.PROTOCOL_VERSION

    /** Constants and sanitization helpers for [LanBeaconPayload]. */
    companion object {
        /** UDP port used for LAN hub discovery beacons. */
        const val BEACON_PORT = 8766

        /** Maximum accepted UDP beacon datagram size in bytes. */
        const val MAX_BEACON_BYTES = 512

        /** Maximum sanitized desktop display name length. */
        const val MAX_DESKTOP_NAME_LENGTH = 64

        /** Default fallback name when a beacon advertises a blank name. */
        const val DEFAULT_DESKTOP_NAME = "SnapLedger Desktop"

        private const val MAX_PORT = 65535

        /** Strips control characters, trims, and bounds [raw] to [MAX_DESKTOP_NAME_LENGTH]. */
        fun sanitizeDesktopName(raw: String): String =
            raw
                .filter { !it.isISOControl() }
                .trim()
                .take(MAX_DESKTOP_NAME_LENGTH)
                .ifEmpty { DEFAULT_DESKTOP_NAME }
    }
}

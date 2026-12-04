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
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LanBeaconBroadcasterTest {
    @Test
    fun when_broadcaster_starts_and_stops_then_lifecycle_is_clean_and_payload_has_no_token() {
        val broadcaster = LanBeaconBroadcaster(ioDispatcher = Dispatchers.IO, intervalMs = 100L)
        broadcaster.start("Test Desktop", 8765)
        broadcaster.stop()

        val encoded =
            SnapJson.encodeToString(
                LanBeaconPayload.serializer(),
                LanBeaconPayload("Test Desktop", 8765),
            )
        assertTrue(encoded.length <= LanBeaconPayload.MAX_BEACON_BYTES)
        assertFalse(encoded.contains("sessionToken"))
    }
}

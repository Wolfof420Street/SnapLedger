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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LanBeaconPayloadTest {
    @Test
    fun when_validating_and_sanitizing_beacon_then_enforces_bounds_and_protocol() {
        val valid =
            LanBeaconPayload(desktopName = "Office Mac", port = 8765, protocolVersion = SyncProtocol.PROTOCOL_VERSION)
        assertTrue(valid.isValid())

        assertFalse(valid.copy(port = 0).isValid())
        assertFalse(valid.copy(port = 70_000).isValid())
        assertFalse(valid.copy(protocolVersion = SyncProtocol.PROTOCOL_VERSION + 1).isValid())

        val dirtyName = "\u0000\u0007  " + "A".repeat(80)
        assertEquals(
            "A".repeat(LanBeaconPayload.MAX_DESKTOP_NAME_LENGTH),
            LanBeaconPayload.sanitizeDesktopName(dirtyName),
        )
        assertEquals(LanBeaconPayload.DEFAULT_DESKTOP_NAME, LanBeaconPayload.sanitizeDesktopName("\n\t  "))
    }
}

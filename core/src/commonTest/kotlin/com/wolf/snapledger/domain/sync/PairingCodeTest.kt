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

import com.wolf.snapledger.domain.model.PairingPayload
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PairingCodeTest {
    @Test
    fun when_encoding_and_parsing_payload_with_special_characters_then_round_trips() {
        // Given
        val original =
            PairingPayload(
                hostIp = "192.168.1.42",
                port = 8765,
                sessionToken = "ABCD-2345",
                desktopName = "Bill's Mac & Linux #1",
            )

        // When
        val encoded = PairingCode.encode(original)
        val parsed = PairingCode.parse(encoded)

        // Then
        assertTrue(parsed.isSuccess)
        assertEquals(original, parsed.getOrThrow())
    }

    @Test
    fun when_parsing_garbage_or_missing_fields_then_returns_failure_without_throwing() {
        // Given
        val inputs =
            listOf(
                "",
                "not-a-pairing-code",
                "https://example.com?host=1.2.3.4",
                "snapledger://pair?host=192.168.1.2&port=99999&token=ABCD&name=Host",
                "snapledger://pair?host=192.168.1.2&port=8765&token=%ZZ&name=Host",
            )

        // When / Then
        inputs.forEach { raw ->
            assertTrue(PairingCode.parse(raw).isFailure, "Expected failure for '$raw'")
        }
    }
}

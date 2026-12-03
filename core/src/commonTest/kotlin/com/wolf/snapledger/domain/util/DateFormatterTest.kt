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
package com.wolf.snapledger.domain.util

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class DateFormatterTest {
    @Test
    fun when_formatting_epoch_zero_and_leap_day_then_returns_expected_iso_dates() {
        // 1970-01-01T00:00:00Z
        assertEquals("1970-01-01", DateFormatter.formatEpochDate(0L, TimeZone.UTC))
        // 2024-02-29T12:00:00Z -> 1709208000000
        assertEquals("2024-02-29", DateFormatter.formatEpochDate(1_709_208_000_000L, TimeZone.UTC))
    }

    @Test
    fun when_formatting_2026_timestamp_near_midnight_then_nairobi_is_next_day_relative_to_utc() {
        // 2026-12-03T22:30:00Z -> UTC is 2026-12-03, Africa/Nairobi (UTC+3) is 2026-12-04 01:30
        val epochMs = 1_796_337_000_000L
        val nairobi = TimeZone.of("Africa/Nairobi")

        assertEquals("2026-12-03", DateFormatter.formatEpochDate(epochMs, TimeZone.UTC))
        assertEquals("2026-12-04", DateFormatter.formatEpochDate(epochMs, nairobi))
    }
}

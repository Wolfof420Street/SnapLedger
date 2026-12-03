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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

class AuthFailureLimiterTest {
    @Test
    fun when_five_failures_within_window_then_locks_out_and_expires_after_60s() {
        // Given
        val clock = FakeClock(10_000L)
        val limiter = AuthFailureLimiter(clock)
        val host = "192.168.1.50"

        // When
        repeat(4) {
            assertNull(limiter.recordFailure(host))
            clock.epochMs += 1_000L
        }
        val lockout = limiter.recordFailure(host)

        // Then
        assertEquals(60L, lockout)
        assertNotNull(limiter.retryAfterSecondsIfLocked(host))

        // When: advance past 60 seconds
        clock.epochMs += 60_000L
        assertNull(limiter.retryAfterSecondsIfLocked(host))
    }

    @Test
    fun when_success_recorded_then_resets_failure_count() {
        // Given
        val clock = FakeClock(10_000L)
        val limiter = AuthFailureLimiter(clock)
        val host = "192.168.1.51"
        repeat(4) { limiter.recordFailure(host) }

        // When
        limiter.recordSuccess(host)
        val afterReset = limiter.recordFailure(host)

        // Then
        assertNull(afterReset)
    }

    private class FakeClock(
        var epochMs: Long,
    ) : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(epochMs)
    }
}

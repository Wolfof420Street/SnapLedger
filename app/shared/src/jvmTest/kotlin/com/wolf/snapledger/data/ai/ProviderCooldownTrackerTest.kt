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
package com.wolf.snapledger.data.ai

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class ProviderCooldownTrackerTest {
    @Test
    fun when_marked_with_cooldown_then_expires_after_elapsed_time_and_caps_max() {
        var nowMs = 10_000L
        val clock =
            object : Clock {
                override fun now(): Instant = Instant.fromEpochMilliseconds(nowMs)
            }
        val tracker = ProviderCooldownTracker(clock)

        assertFalse(tracker.isCoolingDown("p1"))
        tracker.markCooldown("p1", retryAfterSeconds = 10L)
        assertTrue(tracker.isCoolingDown("p1"))

        nowMs += 9_999L
        assertTrue(tracker.isCoolingDown("p1"))

        nowMs += 1L
        assertFalse(tracker.isCoolingDown("p1"))

        tracker.markCooldown("p1", retryAfterSeconds = 9_999L)
        nowMs += ProviderCooldownTracker.MAX_COOLDOWN_SECONDS * 1_000L - 1L
        assertTrue(tracker.isCoolingDown("p1"))
        nowMs += 1L
        assertFalse(tracker.isCoolingDown("p1"))

        tracker.markCooldown("p1", retryAfterSeconds = null)
        assertTrue(tracker.isCoolingDown("p1"))
        tracker.clear("p1")
        assertFalse(tracker.isCoolingDown("p1"))
    }
}

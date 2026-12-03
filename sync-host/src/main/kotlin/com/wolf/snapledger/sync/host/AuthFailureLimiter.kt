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

import kotlin.time.Clock

/**
 * Per-remote-host authentication failure tracker enforcing a 60-second lockout
 * after 5 failed attempts within a 60-second window.
 *
 * @property clock [Clock] used to evaluate failure windows and lockout expiration.
 */
class AuthFailureLimiter(
    private val clock: Clock = Clock.System,
) {
    private val attemptsByHost = mutableMapOf<String, HostAuthState>()

    /**
     * Returns the remaining lockout duration in seconds if [host] is currently locked out,
     * or `null` if requests from [host] are permitted.
     */
    @Synchronized
    fun retryAfterSecondsIfLocked(host: String): Long? {
        val nowMs = clock.now().toEpochMilliseconds()
        val lockedUntil = attemptsByHost[host]?.lockedUntilEpochMs
        return when {
            lockedUntil == null -> {
                null
            }

            nowMs >= lockedUntil -> {
                attemptsByHost.remove(host)
                null
            }

            else -> {
                val remainingMs = lockedUntil - nowMs
                ((remainingMs + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).coerceAtLeast(1L)
            }
        }
    }

    /**
     * Records an authentication failure for [host] and returns the lockout duration in seconds
     * if the failure threshold has been reached.
     */
    @Synchronized
    fun recordFailure(host: String): Long? {
        val nowMs = clock.now().toEpochMilliseconds()
        val state = attemptsByHost.getOrPut(host) { HostAuthState() }
        state.failureTimestampsMs.removeAll { ts -> nowMs - ts >= WINDOW_MS }
        state.failureTimestampsMs.add(nowMs)

        if (state.failureTimestampsMs.size >= MAX_FAILURES) {
            state.lockedUntilEpochMs = nowMs + LOCKOUT_MS
            state.failureTimestampsMs.clear()
            return LOCKOUT_MS / MILLIS_PER_SECOND
        }
        return null
    }

    /**
     * Clears recorded authentication failures for [host] after a successful request.
     */
    @Synchronized
    fun recordSuccess(host: String) {
        attemptsByHost.remove(host)
    }

    private data class HostAuthState(
        val failureTimestampsMs: MutableList<Long> = mutableListOf(),
        var lockedUntilEpochMs: Long? = null,
    )

    /** Rate-limiting constants for [AuthFailureLimiter]. */
    companion object {
        private const val MAX_FAILURES = 5
        private const val WINDOW_MS = 60_000L
        private const val LOCKOUT_MS = 60_000L
        private const val MILLIS_PER_SECOND = 1_000L
    }
}

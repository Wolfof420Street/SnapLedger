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

import kotlin.time.Clock

/**
 * Tracks temporary per-provider cooldown windows after HTTP 429/503 or transient network errors.
 *
 * @property clock [Clock] used to evaluate cooldown expiration.
 */
class ProviderCooldownTracker(
    private val clock: Clock = Clock.System,
) {
    private val cooldownUntilMs = mutableMapOf<String, Long>()

    /**
     * Returns `true` if [providerId] is currently in a cooldown window.
     */
    fun isCoolingDown(providerId: String): Boolean {
        val until = cooldownUntilMs[providerId] ?: return false
        val now = clock.now().toEpochMilliseconds()
        if (now >= until) {
            cooldownUntilMs.remove(providerId)
            return false
        }
        return true
    }

    /**
     * Places [providerId] into cooldown for [retryAfterSeconds] (or [DEFAULT_COOLDOWN_SECONDS]),
     * capped at [MAX_COOLDOWN_SECONDS].
     */
    fun markCooldown(
        providerId: String,
        retryAfterSeconds: Long? = null,
    ) {
        val seconds =
            (retryAfterSeconds ?: DEFAULT_COOLDOWN_SECONDS)
                .coerceIn(1L, MAX_COOLDOWN_SECONDS)
        cooldownUntilMs[providerId] = clock.now().toEpochMilliseconds() + seconds * MILLIS_PER_SECOND
    }

    /**
     * Clears any active cooldown for [providerId].
     */
    fun clear(providerId: String) {
        cooldownUntilMs.remove(providerId)
    }

    /** Cooldown duration constants for [ProviderCooldownTracker]. */
    companion object {
        /** Default cooldown duration in seconds when `Retry-After` is absent. */
        const val DEFAULT_COOLDOWN_SECONDS = 60L

        /** Maximum permitted cooldown duration in seconds. */
        const val MAX_COOLDOWN_SECONDS = 300L

        private const val MILLIS_PER_SECOND = 1_000L
    }
}

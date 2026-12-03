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

import java.security.SecureRandom

/**
 * Generates and normalizes short ephemeral pairing tokens (`XXXX-XXXX`) using [SecureRandom]
 * and an unambiguous alphanumeric alphabet excluding `0`, `O`, `1`, `I`, and `L`.
 */
class PairingTokenGenerator {
    private val random = SecureRandom()

    /**
     * Generates a fresh 8-character pairing token formatted as `XXXX-XXXX`.
     */
    fun generate(): String {
        val chars =
            CharArray(TOKEN_LENGTH) {
                ALPHABET[random.nextInt(ALPHABET.length)]
            }
        val raw = chars.concatToString()
        return "${raw.substring(0, GROUP_SIZE)}-${raw.substring(GROUP_SIZE)}"
    }

    /** Token formatting and normalization helpers. */
    companion object {
        /** Unambiguous token alphabet (excludes `0`, `O`, `1`, `I`, `L`). */
        const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
        private const val TOKEN_LENGTH = 8
        private const val GROUP_SIZE = 4

        /**
         * Normalizes [token] for comparison by stripping dashes/whitespace and uppercasing.
         */
        fun normalize(token: String): String = token.replace("-", "").trim().uppercase()
    }
}

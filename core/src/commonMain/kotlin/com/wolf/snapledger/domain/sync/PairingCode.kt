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

/**
 * Encodes and parses compact `snapledger://pair?...` URI strings for QR and manual pairing.
 */
object PairingCode {
    private const val PREFIX = "snapledger://pair?"
    private const val MAX_PORT = 65535
    private const val BYTE_MASK = 0xFF
    private const val NIBBLE_MASK = 0x0F
    private const val NIBBLE_SHIFT = 4
    private const val HEX_RADIX = 16
    private const val PERCENT_SEQUENCE_LENGTH = 3
    private const val HEX_DIGITS = "0123456789ABCDEF"

    /**
     * Encodes [payload] into a `snapledger://pair?host=...&port=...&token=...&name=...` string.
     */
    fun encode(payload: PairingPayload): String {
        val host = percentEncode(payload.hostIp)
        val token = percentEncode(payload.sessionToken)
        val name = percentEncode(payload.desktopName)
        return "${PREFIX}host=$host&port=${payload.port}&token=$token&name=$name"
    }

    /**
     * Parses [text] into a [PairingPayload], returning [Result.failure] on malformed input
     * without throwing.
     */
    fun parse(text: String): Result<PairingPayload> {
        val trimmed = text.trim()
        if (!trimmed.startsWith(PREFIX)) {
            return Result.failure(IllegalArgumentException("Invalid pairing code prefix"))
        }

        val params = parseQueryParams(trimmed.removePrefix(PREFIX))
        val payload = buildPayloadOrNull(params)
        return if (payload != null) {
            Result.success(payload)
        } else {
            Result.failure(IllegalArgumentException("Missing or invalid pairing parameters"))
        }
    }

    private fun buildPayloadOrNull(params: Map<String, String>): PairingPayload? {
        val host = params["host"]?.takeIf { it.isNotBlank() } ?: return null
        val port = params["port"]?.toIntOrNull()?.takeIf { it in 1..MAX_PORT } ?: return null
        val token = params["token"]?.takeIf { it.isNotBlank() } ?: return null
        val name = params["name"]?.takeIf { it.isNotBlank() } ?: return null
        return PairingPayload(hostIp = host, port = port, sessionToken = token, desktopName = name)
    }

    private fun parseQueryParams(query: String): Map<String, String> =
        buildMap {
            for (pair in query.split('&')) {
                val eqIndex = pair.indexOf('=')
                if (eqIndex > 0) {
                    val key = percentDecode(pair.substring(0, eqIndex))
                    val value = percentDecode(pair.substring(eqIndex + 1))
                    if (key != null && value != null) {
                        put(key, value)
                    }
                }
            }
        }

    private fun percentEncode(value: String): String {
        val bytes = value.encodeToByteArray()
        val sb = StringBuilder(bytes.size)
        for (b in bytes) {
            val code = b.toInt() and BYTE_MASK
            if (isUnreserved(code)) {
                sb.append(code.toChar())
            } else {
                sb.append('%')
                sb.append(HEX_DIGITS[code ushr NIBBLE_SHIFT])
                sb.append(HEX_DIGITS[code and NIBBLE_MASK])
            }
        }
        return sb.toString()
    }

    private fun percentDecode(value: String): String? {
        val out = mutableListOf<Byte>()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%') {
                val decoded = decodePercentByte(value, i) ?: return null
                out.add(decoded)
                i += PERCENT_SEQUENCE_LENGTH
                continue
            }
            out.addAll(decodePlainChar(ch))
            i++
        }
        return out.toByteArray().decodeToString()
    }

    private fun decodePlainChar(ch: Char): List<Byte> =
        if (ch == '+') listOf(' '.code.toByte()) else ch.toString().encodeToByteArray().toList()

    private fun decodePercentByte(
        value: String,
        index: Int,
    ): Byte? {
        if (index + 2 >= value.length) return null
        val hi = value[index + 1].digitToIntOrNull(HEX_RADIX) ?: return null
        val lo = value[index + 2].digitToIntOrNull(HEX_RADIX) ?: return null
        return ((hi shl NIBBLE_SHIFT) or lo).toByte()
    }

    private fun isUnreserved(code: Int): Boolean =
        code in 'A'.code..'Z'.code ||
            code in 'a'.code..'z'.code ||
            code in '0'.code..'9'.code ||
            code == '-'.code ||
            code == '_'.code ||
            code == '.'.code ||
            code == '~'.code
}

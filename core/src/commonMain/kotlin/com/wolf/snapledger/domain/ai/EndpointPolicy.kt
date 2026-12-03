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
package com.wolf.snapledger.domain.ai

/**
 * Validates AI provider endpoint URLs so API keys are never transmitted over cleartext
 * to public hosts.
 */
object EndpointPolicy {
    private const val HTTPS_PREFIX = "https://"
    private const val HTTP_PREFIX = "http://"
    private const val OCTET_10 = 10
    private const val OCTET_172 = 172
    private const val OCTET_172_MIN = 16
    private const val OCTET_172_MAX = 31
    private const val OCTET_192 = 192
    private const val OCTET_168 = 168
    private const val IPV4_OCTETS = 4
    private const val MAX_OCTET = 255

    private val LOCAL_HTTP_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2")

    /**
     * Returns `true` if [url] uses `https://`, or `http://` targeting localhost, `10.0.2.2`,
     * or a private LAN IPv4 address.
     */
    fun isAllowed(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        return when {
            trimmed.startsWith(HTTPS_PREFIX) -> extractHost(trimmed.removePrefix(HTTPS_PREFIX)).isNotBlank()
            trimmed.startsWith(HTTP_PREFIX) -> isAllowedHttpHost(extractHost(trimmed.removePrefix(HTTP_PREFIX)))
            else -> false
        }
    }

    private fun extractHost(afterScheme: String): String {
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        return authority.substringBefore(':')
    }

    private fun isAllowedHttpHost(host: String): Boolean = host in LOCAL_HTTP_HOSTS || isPrivateIpv4(host)

    private fun isPrivateIpv4(host: String): Boolean {
        val parts = host.split('.')
        val octets = if (parts.size == IPV4_OCTETS) parts.mapNotNull { it.toIntOrNull() } else emptyList()
        val hasValidOctets = octets.size == IPV4_OCTETS && octets.all { it in 0..MAX_OCTET }
        if (!hasValidOctets) return false

        val first = octets[0]
        val second = octets[1]
        return first == OCTET_10 ||
            (first == OCTET_192 && second == OCTET_168) ||
            (first == OCTET_172 && second in OCTET_172_MIN..OCTET_172_MAX)
    }
}

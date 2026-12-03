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

import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Plain representation of a local network interface candidate for pure LAN IP selection.
 *
 * @property name Interface name (e.g., `"wlan0"`, `"en0"`, `"docker0"`).
 * @property isUp Whether the interface is currently up.
 * @property isLoopback Whether the interface is a loopback interface.
 * @property isVirtual Whether the interface is marked virtual.
 * @property ipv4 IPv4 host address string.
 */
data class LanAddressCandidate(
    val name: String,
    val isUp: Boolean,
    val isLoopback: Boolean,
    val isVirtual: Boolean,
    val ipv4: String,
)

/**
 * Resolves the best reachable LAN IPv4 address for advertising a pairing payload.
 */
fun interface LanAddressResolver {
    /** Returns the selected IPv4 address, falling back to `"127.0.0.1"`. */
    fun resolveBestIpv4(): String
}

/**
 * Default [LanAddressResolver] enumerating JVM [NetworkInterface]s and selecting the best
 * private LAN IPv4 address via [selectBestLanIp].
 */
class DefaultLanAddressResolver : LanAddressResolver {
    override fun resolveBestIpv4(): String {
        val candidates = collectCandidates()
        return selectBestLanIp(candidates)
    }

    private fun collectCandidates(): List<LanAddressCandidate> {
        val interfaces =
            runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }.getOrNull()
                ?: return emptyList()
        return interfaces.flatMap { iface ->
            val isUp = runCatching { iface.isUp }.getOrDefault(false)
            val isLoopback = runCatching { iface.isLoopback }.getOrDefault(true)
            val isVirtual = iface.isVirtual
            iface.inetAddresses
                .toList()
                .filterIsInstance<Inet4Address>()
                .mapNotNull { addr -> addr.hostAddress }
                .map { ip ->
                    LanAddressCandidate(
                        name = iface.name,
                        isUp = isUp,
                        isLoopback = isLoopback,
                        isVirtual = isVirtual,
                        ipv4 = ip,
                    )
                }
        }
    }

    /** Pure IP selection helpers exposed for deterministic unit testing. */
    companion object {
        private const val FALLBACK_IP = "127.0.0.1"
        private const val RANK_192_168 = 3
        private const val RANK_10 = 2
        private const val RANK_172_16_31 = 1
        private const val OCTET_172_MIN = 16
        private const val OCTET_172_MAX = 31

        private val EXCLUDED_PREFIXES = listOf("docker", "veth", "br-", "virbr", "tun")

        /**
         * Selects the highest-priority private LAN IPv4 address from [candidates],
         * skipping down, loopback, virtual, and container/tunnel interfaces.
         */
        fun selectBestLanIp(candidates: List<LanAddressCandidate>): String {
            val eligible =
                candidates.filter { candidate ->
                    candidate.isUp &&
                        !candidate.isLoopback &&
                        !candidate.isVirtual &&
                        !candidate.ipv4.startsWith("169.254.") &&
                        EXCLUDED_PREFIXES.none { prefix -> candidate.name.startsWith(prefix, ignoreCase = true) }
                }
            return eligible
                .sortedByDescending { priorityRank(it.ipv4) }
                .firstOrNull()
                ?.ipv4
                ?: FALLBACK_IP
        }

        private fun priorityRank(ipv4: String): Int =
            when {
                ipv4.startsWith("192.168.") -> RANK_192_168
                ipv4.startsWith("10.") -> RANK_10
                is172Private(ipv4) -> RANK_172_16_31
                else -> 0
            }

        private fun is172Private(ipv4: String): Boolean {
            if (!ipv4.startsWith("172.")) return false
            val secondOctet = ipv4.split('.').getOrNull(1)?.toIntOrNull() ?: return false
            return secondOctet in OCTET_172_MIN..OCTET_172_MAX
        }
    }
}

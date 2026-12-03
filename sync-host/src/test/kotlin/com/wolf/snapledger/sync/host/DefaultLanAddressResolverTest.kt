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

class DefaultLanAddressResolverTest {
    @Test
    fun when_multiple_interfaces_present_then_prefers_192_168_over_10_172_and_skips_virtual() {
        // Given
        val candidates =
            listOf(
                candidate(name = "lo", isLoopback = true, ipv4 = "127.0.0.1"),
                candidate(name = "docker0", ipv4 = "172.17.0.1"),
                candidate(name = "tun0", ipv4 = "10.8.0.1"),
                candidate(name = "eth0", isUp = false, ipv4 = "192.168.0.5"),
                candidate(name = "en0", ipv4 = "10.0.0.12"),
                candidate(name = "wlan0", ipv4 = "192.168.1.44"),
            )

        // When
        val selected = DefaultLanAddressResolver.selectBestLanIp(candidates)

        // Then
        assertEquals("192.168.1.44", selected)
    }

    @Test
    fun when_no_eligible_interface_exists_then_falls_back_to_loopback() {
        // Given
        val candidates =
            listOf(
                candidate(name = "veth123", ipv4 = "172.18.0.2"),
                candidate(name = "virbr0", isVirtual = true, ipv4 = "192.168.122.1"),
            )

        // When
        val selected = DefaultLanAddressResolver.selectBestLanIp(candidates)

        // Then
        assertEquals("127.0.0.1", selected)
    }

    @Test
    fun when_resolving_from_host_interfaces_then_returns_non_blank_ipv4() {
        val resolved = DefaultLanAddressResolver().resolveBestIpv4()
        kotlin.test.assertTrue(resolved.isNotBlank())
    }

    private fun candidate(
        name: String,
        isUp: Boolean = true,
        isLoopback: Boolean = false,
        isVirtual: Boolean = false,
        ipv4: String,
    ): LanAddressCandidate =
        LanAddressCandidate(
            name = name,
            isUp = isUp,
            isLoopback = isLoopback,
            isVirtual = isVirtual,
            ipv4 = ipv4,
        )
}

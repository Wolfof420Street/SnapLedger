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
package com.wolf.snapledger.data.sync

import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import com.wolf.snapledger.sync.host.LanAddressResolver
import com.wolf.snapledger.sync.host.LanHostController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class JvmLanHubGatewayTest {
    @Test
    fun when_starting_regenerating_notifying_and_stopping_then_delegates_to_controller() =
        runTest {
            val controller =
                LanHostController(
                    repository = InMemoryLedgerRepository(),
                    desktopName = "HubTest",
                    addressResolver = LanAddressResolver { "127.0.0.1" },
                )
            val gateway = JvmLanHubGateway(controller)
            assertTrue(gateway.isHubSupported)
            assertIs<LanHubState.Stopped>(gateway.state.value)

            gateway.start(port = 0)
            val running = gateway.state.first { it is LanHubState.Running } as LanHubState.Running
            val firstToken = running.payload.sessionToken

            gateway.regenerateToken()
            val rotated =
                gateway.state.first {
                    it is LanHubState.Running && it.payload.sessionToken != firstToken
                } as LanHubState.Running
            assertNotEquals(firstToken, rotated.payload.sessionToken)

            gateway.notifyEntriesChanged()
            gateway.stop()
            val stopped = gateway.state.first { it is LanHubState.Stopped }
            assertIs<LanHubState.Stopped>(stopped)
        }
}

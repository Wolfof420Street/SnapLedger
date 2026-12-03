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

import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LanHostControllerTest {
    @Test
    fun when_starting_on_port_zero_regenerating_and_stopping_then_updates_state_correctly() =
        runTest {
            // Given
            val controller =
                LanHostController(
                    repository = InMemoryLedgerRepository(),
                    desktopName = "TestDesktop",
                    addressResolver = LanAddressResolver { "127.0.0.1" },
                )
            assertIs<LanServerState.Stopped>(controller.state.value)

            // When: start on ephemeral port 0
            controller.start(port = 0)
            val running = assertIs<LanServerState.Running>(controller.state.value)
            assertTrue(running.payload.port > 0)
            assertEquals("127.0.0.1", running.payload.hostIp)

            // When: regenerate token
            val firstToken = running.payload.sessionToken
            controller.regenerateToken()
            val updated = assertIs<LanServerState.Running>(controller.state.value)
            assertNotEquals(firstToken, updated.payload.sessionToken)

            // When: stop then restart
            controller.stop()
            assertIs<LanServerState.Stopped>(controller.state.value)

            controller.start(port = 0)
            val restarted = assertIs<LanServerState.Running>(controller.state.value)
            assertTrue(restarted.payload.port > 0)
            controller.stop()
            assertIs<LanServerState.Stopped>(controller.state.value)
        }

    private fun assertEquals(
        expected: String,
        actual: String,
    ) {
        kotlin.test.assertEquals(expected, actual)
    }
}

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

import com.wolf.snapledger.sync.host.LanHostController
import com.wolf.snapledger.sync.host.LanServerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Desktop JVM [LanHubGateway] backed by [LanHostController].
 *
 * @property controller Embedded Ktor CIO LAN host controller.
 */
class JvmLanHubGateway(
    private val controller: LanHostController,
) : LanHubGateway {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val isHubSupported: Boolean = true

    override val state: StateFlow<LanHubState> =
        controller.state
            .map { serverState -> serverState.toHubState() }
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = controller.state.value.toHubState(),
            )

    override suspend fun start(port: Int) {
        controller.start(port)
    }

    override fun stop() {
        controller.stop()
    }

    override suspend fun regenerateToken() {
        controller.regenerateToken()
    }

    override fun notifyEntriesChanged() {
        controller.notifyEntriesChanged()
    }

    private fun LanServerState.toHubState(): LanHubState =
        when (this) {
            LanServerState.Stopped -> LanHubState.Stopped
            is LanServerState.Running -> LanHubState.Running(payload)
            is LanServerState.Failed -> LanHubState.Failed(reason)
        }
}

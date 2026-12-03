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
package com.wolf.snapledger

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.wolf.snapledger.data.sync.LanHubGateway
import com.wolf.snapledger.di.snapLedgerModules
import org.koin.core.context.startKoin
import java.awt.Dimension

private const val DEFAULT_WINDOW_WIDTH_DP = 1100
private const val DEFAULT_WINDOW_HEIGHT_DP = 720
private const val MIN_WINDOW_WIDTH_PX = 800
private const val MIN_WINDOW_HEIGHT_PX = 600

/**
 * Desktop JVM entry point for the SnapLedger application.
 */
fun main() {
    val koinApp =
        startKoin {
            modules(snapLedgerModules())
        }
    val lanHubGateway = koinApp.koin.get<LanHubGateway>()

    application {
        val windowState =
            rememberWindowState(
                width = DEFAULT_WINDOW_WIDTH_DP.dp,
                height = DEFAULT_WINDOW_HEIGHT_DP.dp,
            )
        Window(
            onCloseRequest = {
                lanHubGateway.stop()
                exitApplication()
            },
            state = windowState,
            title = "SnapLedger",
        ) {
            window.minimumSize = Dimension(MIN_WINDOW_WIDTH_PX, MIN_WINDOW_HEIGHT_PX)
            App()
        }
    }
}

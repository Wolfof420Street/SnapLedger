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

import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.sync.PairingCode
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.sync.host.DefaultLanAddressResolver
import com.wolf.snapledger.sync.host.PairingTokenGenerator
import com.wolf.snapledger.sync.host.configureSnapLedgerSync
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow

private const val SERVER_PORT = 8080
private const val EVENT_BUS_CAPACITY = 16

/**
 * Starts the standalone SnapLedger Ktor HTTP server and prints its pairing code once at startup.
 */
fun main() {
    val token = PairingTokenGenerator().generate()
    val hostIp = DefaultLanAddressResolver().resolveBestIpv4()
    val desktopName = "SnapLedger Server"
    val pairingCode =
        PairingCode.encode(
            PairingPayload(
                hostIp = hostIp,
                port = SERVER_PORT,
                sessionToken = token,
                desktopName = desktopName,
            ),
        )
    println("SnapLedger pairing code: $pairingCode")

    embeddedServer(Netty, port = SERVER_PORT, host = "0.0.0.0") {
        module(sessionToken = token, desktopName = desktopName)
    }.start(wait = true)
}

/**
 * Configures the standalone Ktor server with SnapLedger LAN sync routes and root health text.
 */
fun Application.module(
    repository: LedgerRepository = InMemoryLedgerRepository(),
    sessionToken: String = PairingTokenGenerator().generate(),
    desktopName: String = "SnapLedger Server",
    eventBus: MutableSharedFlow<SyncEvent> =
        MutableSharedFlow(
            extraBufferCapacity = EVENT_BUS_CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        ),
) {
    configureSnapLedgerSync(
        repository = repository,
        sessionToken = sessionToken,
        desktopName = desktopName,
        eventBus = eventBus,
    )
    routing {
        get("/") {
            call.respondText(sayHello("Ktor"))
        }
    }
}

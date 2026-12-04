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

import com.wolf.snapledger.domain.model.SyncEnvelope
import com.wolf.snapledger.domain.repository.InMemoryReceiptImageStore
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.sync.HealthResponse
import com.wolf.snapledger.domain.sync.SnapJson
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.domain.sync.SyncEventType
import com.wolf.snapledger.domain.sync.SyncProtocol
import com.wolf.snapledger.domain.sync.SyncResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.security.MessageDigest
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/**
 * Configures engine-agnostic SnapLedger LAN synchronization routes, token authentication,
 * rate-limiting, JSON serialization, and WebSocket event streaming on this Ktor [Application].
 */
fun Application.configureSnapLedgerSync(
    repository: LedgerRepository,
    sessionToken: String,
    desktopName: String,
    eventBus: MutableSharedFlow<SyncEvent>,
    clock: Clock = Clock.System,
    authFailureLimiter: AuthFailureLimiter = AuthFailureLimiter(clock),
    receiptImageStore: ReceiptImageStore = InMemoryReceiptImageStore(),
) {
    configureSnapLedgerSync(
        repository = repository,
        sessionTokenProvider = { sessionToken },
        desktopName = desktopName,
        eventBus = eventBus,
        clock = clock,
        authFailureLimiter = authFailureLimiter,
        receiptImageStore = receiptImageStore,
    )
}

/**
 * Overload of [configureSnapLedgerSync] accepting a dynamic [sessionTokenProvider] so
 * [LanHostController] can rotate pairing tokens without restarting the server.
 */
fun Application.configureSnapLedgerSync(
    repository: LedgerRepository,
    sessionTokenProvider: () -> String,
    desktopName: String,
    eventBus: MutableSharedFlow<SyncEvent>,
    clock: Clock = Clock.System,
    authFailureLimiter: AuthFailureLimiter = AuthFailureLimiter(clock),
    receiptImageStore: ReceiptImageStore = InMemoryReceiptImageStore(),
) {
    install(ContentNegotiation) {
        json(SnapJson)
    }
    install(WebSockets) {
        pingPeriod = 15.seconds
        timeout = 15.seconds
    }

    val authPlugin = createTokenAuthPlugin(sessionTokenProvider, authFailureLimiter)
    routing {
        route(SyncProtocol.ROUTE_HEALTH) {
            install(authPlugin)
            healthRoute(repository, desktopName)
        }
        route(SyncProtocol.ROUTE_SYNC) {
            install(authPlugin)
            syncRoute(repository, eventBus, clock)
        }
        route(SyncProtocol.ROUTE_EVENTS) {
            install(authPlugin)
            eventsRoute(eventBus)
        }
        route("${SyncProtocol.ROUTE_RECEIPTS}/{fileName}") {
            install(authPlugin)
            receiptsRoute(receiptImageStore)
        }
    }
}

private fun createTokenAuthPlugin(
    sessionTokenProvider: () -> String,
    authFailureLimiter: AuthFailureLimiter,
) = createRouteScopedPlugin("SnapLedgerAuth") {
    onCall { call ->
        val remoteHost = call.request.origin.remoteHost
        val lockedRetryAfter = authFailureLimiter.retryAfterSecondsIfLocked(remoteHost)
        if (lockedRetryAfter != null) {
            call.response.header(HttpHeaders.RetryAfter, lockedRetryAfter.toString())
            call.respond(HttpStatusCode.TooManyRequests, "Locked out")
            return@onCall
        }

        val presented = call.request.headers[SyncProtocol.HEADER_TOKEN].orEmpty()
        val expected = sessionTokenProvider()
        if (!constantTimeTokenEquals(expected, presented)) {
            val lockoutSeconds = authFailureLimiter.recordFailure(remoteHost)
            if (lockoutSeconds != null) {
                call.response.header(HttpHeaders.RetryAfter, lockoutSeconds.toString())
                call.respond(HttpStatusCode.TooManyRequests, "Locked out")
            } else {
                call.respond(HttpStatusCode.Unauthorized, "Unauthorized")
            }
            return@onCall
        }

        authFailureLimiter.recordSuccess(remoteHost)
    }
}

private fun Route.healthRoute(
    repository: LedgerRepository,
    desktopName: String,
) {
    get {
        val count = repository.observeAllEntries().first().size
        call.respond(
            HealthResponse(
                desktopName = desktopName,
                entryCount = count,
                protocolVersion = SyncProtocol.PROTOCOL_VERSION,
            ),
        )
    }
}

private fun Route.syncRoute(
    repository: LedgerRepository,
    eventBus: MutableSharedFlow<SyncEvent>,
    clock: Clock,
) {
    post {
        val envelope = call.receive<SyncEnvelope>()
        val applied = repository.upsertAllByLastWriteWins(envelope.entries).getOrThrow()
        if (applied > 0) {
            eventBus.tryEmit(
                SyncEvent(
                    type = SyncEventType.ENTRIES_UPDATED,
                    timestampEpochMs = clock.now().toEpochMilliseconds(),
                ),
            )
        }
        val allEntries = repository.getAllEntriesForSync()
        call.respond(
            SyncResponse(
                acceptedCount = applied,
                serverEntries = allEntries,
            ),
        )
    }
}

private fun Route.eventsRoute(eventBus: SharedFlow<SyncEvent>) {
    webSocket {
        val senderJob =
            launch {
                eventBus.collect { event ->
                    send(Frame.Text(SnapJson.encodeToString(SyncEvent.serializer(), event)))
                }
            }
        try {
            for (ignored in incoming) {
                // Keep session open until client closes.
            }
        } finally {
            senderJob.cancel()
        }
    }
}

private fun constantTimeTokenEquals(
    expected: String,
    presented: String,
): Boolean {
    val expectedNormalized = PairingTokenGenerator.normalize(expected)
    val presentedNormalized = PairingTokenGenerator.normalize(presented)
    if (expectedNormalized.isEmpty() || presentedNormalized.isEmpty()) return false
    return MessageDigest.isEqual(
        expectedNormalized.encodeToByteArray(),
        presentedNormalized.encodeToByteArray(),
    )
}

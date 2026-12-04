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

import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.model.SyncEnvelope
import com.wolf.snapledger.domain.repository.InMemoryReceiptImageStore
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.sync.HealthResponse
import com.wolf.snapledger.domain.sync.SnapJson
import com.wolf.snapledger.domain.sync.SyncClient
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.domain.sync.SyncFailure
import com.wolf.snapledger.domain.sync.SyncProtocol
import com.wolf.snapledger.domain.sync.SyncReport
import com.wolf.snapledger.domain.sync.SyncResponse
import com.wolf.snapledger.domain.util.suspendRunCatching
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow

/**
 * Ktor-based [SyncClient] communicating over HTTP and WebSockets with a paired LAN host.
 *
 * @property httpClient Shared Ktor [HttpClient] configured via [createSnapLedgerHttpClient].
 * @property repository Local [LedgerRepository] used to read pending entries and merge updates.
 */
class KtorLanSyncClient(
    private val httpClient: HttpClient,
    private val repository: LedgerRepository,
    private val receiptImageStore: ReceiptImageStore = InMemoryReceiptImageStore(),
) : SyncClient {
    private val _isLiveConnected = MutableStateFlow(false)

    override val isLiveConnected: StateFlow<Boolean> = _isLiveConnected.asStateFlow()

    override suspend fun testConnection(payload: PairingPayload): Result<HealthResponse> =
        executeMapped {
            val response =
                httpClient.get(httpUrl(payload, SyncProtocol.ROUTE_HEALTH)) {
                    header(SyncProtocol.HEADER_TOKEN, payload.sessionToken)
                }
            ensureSuccess(response)
            val health = response.body<HealthResponse>()
            if (health.protocolVersion != SyncProtocol.PROTOCOL_VERSION) {
                throw SyncFailure.IncompatibleProtocol(
                    serverVersion = health.protocolVersion,
                    expectedVersion = SyncProtocol.PROTOCOL_VERSION,
                )
            }
            health
        }

    override suspend fun syncOnce(payload: PairingPayload): Result<SyncReport> =
        executeMapped {
            val pending = repository.getPendingSyncEntries()
            val response =
                httpClient.post(httpUrl(payload, SyncProtocol.ROUTE_SYNC)) {
                    header(SyncProtocol.HEADER_TOKEN, payload.sessionToken)
                    contentType(ContentType.Application.Json)
                    setBody(SyncEnvelope(entries = pending))
                }
            ensureSuccess(response)
            val syncResponse = response.body<SyncResponse>()
            repository.markEntriesSynced(pending).getOrThrow()
            val applied = repository.upsertAllByLastWriteWins(syncResponse.serverEntries).getOrThrow()
            val localEntries = repository.getAllEntriesForSync()
            uploadPendingReceipts(
                httpClient = httpClient,
                payload = payload,
                entries = pending + localEntries,
                receiptImageStore = receiptImageStore,
            )
            downloadMissingReceipts(
                httpClient = httpClient,
                payload = payload,
                serverEntries = syncResponse.serverEntries,
                receiptImageStore = receiptImageStore,
            )
            SyncReport(
                pushedCount = pending.size,
                pulledCount = syncResponse.serverEntries.size,
                appliedCount = applied,
            )
        }

    @Suppress("TooGenericExceptionCaught")
    override fun observeRemoteEvents(payload: PairingPayload): Flow<SyncEvent> =
        flow {
            var backoffMs = INITIAL_BACKOFF_MS
            while (true) {
                try {
                    httpClient.webSocket(
                        urlString = wsUrl(payload, SyncProtocol.ROUTE_EVENTS),
                        request = {
                            header(SyncProtocol.HEADER_TOKEN, payload.sessionToken)
                            timeout {
                                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                            }
                        },
                    ) {
                        _isLiveConnected.value = true
                        backoffMs = INITIAL_BACKOFF_MS
                        try {
                            for (frame in incoming) {
                                if (frame is Frame.Text) {
                                    val event = SnapJson.decodeFromString(SyncEvent.serializer(), frame.readText())
                                    emit(event)
                                }
                            }
                        } finally {
                            _isLiveConnected.value = false
                        }
                    }
                } catch (cancellation: CancellationException) {
                    _isLiveConnected.value = false
                    throw cancellation
                } catch (throwable: Throwable) {
                    _isLiveConnected.value = false
                    if (isUnauthorizedError(throwable)) {
                        throw SyncFailure.Unauthorized()
                    }
                }
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
            }
        }

    private suspend inline fun <T> executeMapped(crossinline block: suspend () -> T): Result<T> =
        suspendRunCatching { block() }.recoverCatching { throwable ->
            throw mapThrowable(throwable)
        }

    private suspend fun ensureSuccess(response: HttpResponse) {
        if (response.status == HttpStatusCode.OK) return
        val failure =
            when (response.status) {
                HttpStatusCode.Unauthorized -> {
                    SyncFailure.Unauthorized()
                }

                HttpStatusCode.TooManyRequests -> {
                    val retryAfter = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
                    SyncFailure.LockedOut(retryAfterSeconds = retryAfter)
                }

                else -> {
                    SyncFailure.ServerError(
                        statusCode = response.status.value,
                        details = runCatching { response.bodyAsText() }.getOrNull(),
                    )
                }
            }
        throw failure
    }

    private fun mapThrowable(throwable: Throwable): Throwable =
        when (throwable) {
            is SyncFailure -> {
                throwable
            }

            is CancellationException -> {
                throwable
            }

            else -> {
                SyncFailure.Unreachable(
                    message = throwable.message ?: "Sync host unreachable",
                    cause = throwable,
                )
            }
        }

    private fun isUnauthorizedError(throwable: Throwable): Boolean =
        throwable is SyncFailure.Unauthorized ||
            throwable.message?.contains("401") == true

    private fun httpUrl(
        payload: PairingPayload,
        route: String,
    ): String = "http://${payload.hostIp}:${payload.port}$route"

    private fun wsUrl(
        payload: PairingPayload,
        route: String,
    ): String = "ws://${payload.hostIp}:${payload.port}$route"

    /** Backoff constants for WebSocket reconnection. */
    companion object {
        private const val INITIAL_BACKOFF_MS = 1_000L
        private const val MAX_BACKOFF_MS = 15_000L
    }
}

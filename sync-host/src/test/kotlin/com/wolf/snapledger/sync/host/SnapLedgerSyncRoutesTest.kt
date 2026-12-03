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

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncEnvelope
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import com.wolf.snapledger.domain.sync.HealthResponse
import com.wolf.snapledger.domain.sync.SnapJson
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.domain.sync.SyncEventType
import com.wolf.snapledger.domain.sync.SyncProtocol
import com.wolf.snapledger.domain.sync.SyncResponse
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SnapLedgerSyncRoutesTest {
    private val validToken = "ABCD-2345"

    @Test
    fun when_missing_or_wrong_token_on_all_routes_then_returns_401_and_rejects_ws_before_upgrade() =
        testApplication {
            val repo = InMemoryLedgerRepository()
            val eventBus =
                MutableSharedFlow<SyncEvent>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
            application {
                configureSnapLedgerSync(
                    repository = repo,
                    sessionToken = validToken,
                    desktopName = "TestHost",
                    eventBus = eventBus,
                )
            }
            val wsClient = createClient { install(WebSockets) }

            assertEquals(HttpStatusCode.Unauthorized, client.get(SyncProtocol.ROUTE_HEALTH).status)
            assertEquals(
                HttpStatusCode.Unauthorized,
                client.get(SyncProtocol.ROUTE_HEALTH) { header(SyncProtocol.HEADER_TOKEN, "WRONG") }.status,
            )
            assertEquals(
                HttpStatusCode.Unauthorized,
                client.post(SyncProtocol.ROUTE_SYNC) { header(SyncProtocol.HEADER_TOKEN, "WRONG") }.status,
            )
            assertFailsWith<Throwable> {
                wsClient.webSocket(SyncProtocol.ROUTE_EVENTS) {}
            }
        }

    @Test
    fun when_five_bad_attempts_occur_then_returns_429_with_retry_after() =
        testApplication {
            val repo = InMemoryLedgerRepository()
            val eventBus =
                MutableSharedFlow<SyncEvent>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
            application {
                configureSnapLedgerSync(
                    repository = repo,
                    sessionToken = validToken,
                    desktopName = "TestHost",
                    eventBus = eventBus,
                )
            }

            repeat(4) {
                val res = client.get(SyncProtocol.ROUTE_HEALTH) { header(SyncProtocol.HEADER_TOKEN, "BAD1") }
                assertEquals(HttpStatusCode.Unauthorized, res.status)
            }
            val fifth = client.get(SyncProtocol.ROUTE_HEALTH) { header(SyncProtocol.HEADER_TOKEN, "BAD2") }
            assertEquals(HttpStatusCode.TooManyRequests, fifth.status)
            assertTrue((fifth.headers["Retry-After"]?.toLongOrNull() ?: 0L) > 0L)
        }

    @Test
    fun when_requesting_health_with_valid_token_then_returns_non_deleted_count_and_protocol() =
        testApplication {
            val repo = InMemoryLedgerRepository()
            repo.upsertEntry(entry(id = "e1", isDeleted = false)).getOrThrow()
            repo.upsertEntry(entry(id = "e2", isDeleted = true)).getOrThrow()
            val eventBus =
                MutableSharedFlow<SyncEvent>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
            application {
                configureSnapLedgerSync(
                    repository = repo,
                    sessionToken = validToken,
                    desktopName = "DesktopHub",
                    eventBus = eventBus,
                )
            }
            val jsonClient = createClient { install(ContentNegotiation) { json(SnapJson) } }

            val response =
                jsonClient.get(SyncProtocol.ROUTE_HEALTH) {
                    header(SyncProtocol.HEADER_TOKEN, "ABCD2345")
                }
            assertEquals(HttpStatusCode.OK, response.status)
            val body = response.body<HealthResponse>()
            assertEquals("DesktopHub", body.desktopName)
            assertEquals(1, body.entryCount)
            assertEquals(SyncProtocol.PROTOCOL_VERSION, body.protocolVersion)
        }

    @Test
    fun when_syncing_and_listening_on_websocket_then_merges_lww_returns_tombstones_and_emits_event() =
        testApplication {
            val repo = InMemoryLedgerRepository()
            val tombstone = entry(id = "t1", isDeleted = true, updatedAt = 500L)
            repo.upsertEntry(tombstone).getOrThrow()
            val eventBus =
                MutableSharedFlow<SyncEvent>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
            application {
                configureSnapLedgerSync(
                    repository = repo,
                    sessionToken = validToken,
                    desktopName = "DesktopHub",
                    eventBus = eventBus,
                )
            }
            val jsonClient = createClient { install(ContentNegotiation) { json(SnapJson) } }
            val wsClient = createClient { install(WebSockets) }

            val event =
                coroutineScope {
                    val wsJob = async { readOneSyncEvent(wsClient) }

                    eventBus.subscriptionCount.first { it > 0 }
                    val incomingEntry = entry(id = "e-new", updatedAt = 2_000L, syncStatus = SyncStatus.PENDING_SYNC)
                    val syncRes =
                        jsonClient.post(SyncProtocol.ROUTE_SYNC) {
                            header(SyncProtocol.HEADER_TOKEN, validToken)
                            contentType(ContentType.Application.Json)
                            setBody(SyncEnvelope(entries = listOf(incomingEntry)))
                        }
                    assertEquals(HttpStatusCode.OK, syncRes.status)
                    val body = syncRes.body<SyncResponse>()
                    assertEquals(1, body.acceptedCount)
                    assertEquals(2, body.serverEntries.size)
                    assertTrue(body.serverEntries.any { it.id == "t1" && it.isDeleted })

                    wsJob.await()
                }
            assertEquals(SyncEventType.ENTRIES_UPDATED, event?.type)
        }

    private suspend fun readOneSyncEvent(wsClient: io.ktor.client.HttpClient): SyncEvent? {
        var received: SyncEvent? = null
        wsClient.webSocket(
            urlString = SyncProtocol.ROUTE_EVENTS,
            request = { header(SyncProtocol.HEADER_TOKEN, validToken) },
        ) {
            val frame = incoming.receive() as Frame.Text
            received = SnapJson.decodeFromString(SyncEvent.serializer(), frame.readText())
        }
        return received
    }

    private fun entry(
        id: String,
        isDeleted: Boolean = false,
        updatedAt: Long = 1_000L,
        syncStatus: SyncStatus = SyncStatus.SYNCED,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = "Merchant $id",
            amountCents = 1_000L,
            currency = "USD",
            category = ExpenseCategory.TRAVEL,
            transactionDateEpochMs = 1_000L,
            isDeleted = isDeleted,
            syncStatus = syncStatus,
            updatedAtEpochMs = updatedAt,
        )
}

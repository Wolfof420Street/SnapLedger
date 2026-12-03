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

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import com.wolf.snapledger.domain.sync.HealthResponse
import com.wolf.snapledger.domain.sync.SnapJson
import com.wolf.snapledger.domain.sync.SyncFailure
import com.wolf.snapledger.domain.sync.SyncResponse
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class KtorLanSyncClientTest {
    private val payload =
        PairingPayload(
            hostIp = "127.0.0.1",
            port = 8765,
            sessionToken = "ABCD-2345",
            desktopName = "Hub",
        )

    @Test
    fun when_health_returns_200_with_matching_protocol_then_test_connection_succeeds() =
        runTest {
            val engine =
                MockEngine {
                    respond(
                        content = SnapJson.encodeToString(HealthResponse.serializer(), HealthResponse("Hub", 3, 1)),
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders(),
                    )
                }
            val client = KtorLanSyncClient(createSnapLedgerHttpClient(engine), InMemoryLedgerRepository())

            val result = client.testConnection(payload)
            assertEquals(3, result.getOrThrow().entryCount)
        }

    @Test
    fun when_health_returns_401_then_fails_with_unauthorized() =
        runTest {
            val engine =
                MockEngine {
                    respond(content = "Unauthorized", status = HttpStatusCode.Unauthorized)
                }
            val client = KtorLanSyncClient(createSnapLedgerHttpClient(engine), InMemoryLedgerRepository())

            val error = client.testConnection(payload).exceptionOrNull()
            assertIs<SyncFailure.Unauthorized>(error)
        }

    @Test
    fun when_health_returns_429_then_fails_with_locked_out_and_retry_after() =
        runTest {
            val engine =
                MockEngine {
                    respond(
                        content = "Locked out",
                        status = HttpStatusCode.TooManyRequests,
                        headers = headersOf(HttpHeaders.RetryAfter, "45"),
                    )
                }
            val client = KtorLanSyncClient(createSnapLedgerHttpClient(engine), InMemoryLedgerRepository())

            val error = assertIs<SyncFailure.LockedOut>(client.testConnection(payload).exceptionOrNull())
            assertEquals(45L, error.retryAfterSeconds)
        }

    @Test
    fun when_health_returns_mismatched_protocol_version_then_fails_with_incompatible_protocol() =
        runTest {
            val engine =
                MockEngine {
                    respond(
                        content = SnapJson.encodeToString(HealthResponse.serializer(), HealthResponse("Hub", 0, 99)),
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders(),
                    )
                }
            val client = KtorLanSyncClient(createSnapLedgerHttpClient(engine), InMemoryLedgerRepository())

            val error = assertIs<SyncFailure.IncompatibleProtocol>(client.testConnection(payload).exceptionOrNull())
            assertEquals(99, error.serverVersion)
        }

    @Test
    fun when_network_fails_then_fails_with_unreachable() =
        runTest {
            val engine =
                MockEngine {
                    throw IOException("Connection refused")
                }
            val client = KtorLanSyncClient(createSnapLedgerHttpClient(engine), InMemoryLedgerRepository())

            val error = client.testConnection(payload).exceptionOrNull()
            assertIs<SyncFailure.Unreachable>(error)
        }

    @Test
    fun when_sync_once_succeeds_then_pushes_pending_marks_synced_via_cas_and_pulls_server_rows() =
        runTest {
            val repo = InMemoryLedgerRepository()
            val localPending = entry(id = "m1", updatedAt = 1_000L, syncStatus = SyncStatus.PENDING_SYNC)
            val serverOnly = entry(id = "d1", updatedAt = 2_000L, syncStatus = SyncStatus.SYNCED)
            repo.upsertEntry(localPending).getOrThrow()

            val engine =
                MockEngine {
                    respond(
                        content =
                            SnapJson.encodeToString(
                                SyncResponse.serializer(),
                                SyncResponse(acceptedCount = 1, serverEntries = listOf(localPending, serverOnly)),
                            ),
                        status = HttpStatusCode.OK,
                        headers = jsonHeaders(),
                    )
                }
            val client = KtorLanSyncClient(createSnapLedgerHttpClient(engine), repo)

            val report = client.syncOnce(payload).getOrThrow()
            assertEquals(1, report.pushedCount)
            assertEquals(2, report.pulledCount)
            assertEquals(1, report.appliedCount)

            val stored = repo.observeAllEntries().first().associateBy { it.id }
            assertEquals(SyncStatus.SYNCED, stored["m1"]?.syncStatus)
            assertEquals(SyncStatus.SYNCED, stored["d1"]?.syncStatus)
        }

    @Test
    fun when_cancellation_occurs_during_sync_then_propagates_cancellation() =
        runTest {
            val engine =
                MockEngine {
                    throw CancellationException("cancelled")
                }
            val client = KtorLanSyncClient(createSnapLedgerHttpClient(engine), InMemoryLedgerRepository())

            assertFailsWith<CancellationException> {
                client.testConnection(payload)
            }
        }

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun entry(
        id: String,
        updatedAt: Long,
        syncStatus: SyncStatus,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = "Merchant $id",
            amountCents = 1_000L,
            currency = "USD",
            category = ExpenseCategory.TRAVEL,
            transactionDateEpochMs = 1_000L,
            syncStatus = syncStatus,
            updatedAtEpochMs = updatedAt,
        )
}

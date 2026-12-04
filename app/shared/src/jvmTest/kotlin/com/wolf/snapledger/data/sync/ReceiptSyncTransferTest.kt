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
import com.wolf.snapledger.domain.repository.InMemoryReceiptImageStore
import com.wolf.snapledger.domain.sync.SnapJson
import com.wolf.snapledger.domain.sync.SyncProtocol
import com.wolf.snapledger.domain.sync.SyncResponse
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReceiptSyncTransferTest {
    private val payload = PairingPayload("127.0.0.1", 8765, "ABCD-2345", "Hub")
    private val validJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

    @Test
    fun when_syncing_with_receipts_then_uploads_downloads_skips_tombstones_and_retries_failures() =
        runTest {
            val repo = InMemoryLedgerRepository()
            val imageStore = InMemoryReceiptImageStore()
            imageStore.save("local_1.jpg", validJpeg)
            repo.upsertEntry(entry(id = "e1", receiptFileName = "local_1.jpg", syncStatus = SyncStatus.PENDING_SYNC))

            val serverEntries =
                listOf(
                    entry(id = "e2", receiptFileName = "remote_2.jpg", isDeleted = false),
                    entry(id = "e3", receiptFileName = "deleted_3.jpg", isDeleted = true),
                )

            val putCount = mutableListOf<String>()
            val getPaths = mutableListOf<String>()
            val engine = createMockEngine(serverEntries, putCount, getPaths)
            val client = KtorLanSyncClient(createSnapLedgerHttpClient(engine), repo, imageStore)

            val firstSync = client.syncOnce(payload)
            assertTrue(firstSync.isSuccess)
            assertEquals(listOf("${SyncProtocol.ROUTE_RECEIPTS}/local_1.jpg"), putCount)
            assertFalse(imageStore.exists("remote_2.jpg"))
            assertFalse(imageStore.exists("deleted_3.jpg"))
            assertFalse("${SyncProtocol.ROUTE_RECEIPTS}/deleted_3.jpg" in getPaths)

            val secondSync = client.syncOnce(payload)
            assertTrue(secondSync.isSuccess)
            assertTrue(imageStore.exists("remote_2.jpg"))
            assertContentEquals(validJpeg, imageStore.read("remote_2.jpg"))
            assertFalse(imageStore.exists("deleted_3.jpg"))
        }

    private fun createMockEngine(
        serverEntries: List<LedgerEntry>,
        putCount: MutableList<String>,
        getPaths: MutableList<String>,
    ): MockEngine {
        var failDownloadOnce = true
        return MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path == SyncProtocol.ROUTE_SYNC && request.method == HttpMethod.Post -> {
                    respond(
                        SnapJson.encodeToString(SyncResponse.serializer(), SyncResponse(1, serverEntries)),
                        HttpStatusCode.OK,
                        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                path.startsWith(SyncProtocol.ROUTE_RECEIPTS) && request.method == HttpMethod.Put -> {
                    putCount += path
                    respond("", HttpStatusCode.NoContent)
                }

                path == "${SyncProtocol.ROUTE_RECEIPTS}/remote_2.jpg" && request.method == HttpMethod.Get -> {
                    getPaths += path
                    if (failDownloadOnce) {
                        failDownloadOnce = false
                        respond("Temp error", HttpStatusCode.ServiceUnavailable)
                    } else {
                        respond(
                            validJpeg,
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, ContentType.Image.JPEG.toString()),
                        )
                    }
                }

                else -> {
                    getPaths += path
                    respond("Not Found", HttpStatusCode.NotFound)
                }
            }
        }
    }

    private fun entry(
        id: String,
        receiptFileName: String?,
        isDeleted: Boolean = false,
        syncStatus: SyncStatus = SyncStatus.SYNCED,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = "Merchant $id",
            amountCents = 10_000L,
            currency = "KES",
            category = ExpenseCategory.OTHER,
            transactionDateEpochMs = 1_700_000_000_000L,
            receiptFileName = receiptFileName,
            isDeleted = isDeleted,
            syncStatus = syncStatus,
            updatedAtEpochMs = 1_700_000_000_000L,
        )
}

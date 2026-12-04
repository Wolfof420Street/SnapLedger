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

import com.wolf.snapledger.domain.ai.ReceiptInputGuard
import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import com.wolf.snapledger.domain.repository.InMemoryReceiptImageStore
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.domain.sync.SyncProtocol
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class ReceiptSyncRoutesTest {
    private val token = "ABCD-2345"
    private val validJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    private val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D)

    @Test
    fun when_unauthenticated_or_locked_out_then_returns_401_and_429() =
        testApplication {
            application {
                configureSnapLedgerSync(
                    repository = InMemoryLedgerRepository(),
                    sessionToken = token,
                    desktopName = "Hub",
                    eventBus = MutableSharedFlow<SyncEvent>(),
                    receiptImageStore = InMemoryReceiptImageStore(),
                )
            }

            repeat(4) {
                val res =
                    client.get("${SyncProtocol.ROUTE_RECEIPTS}/r1.jpg") {
                        header(SyncProtocol.HEADER_TOKEN, "WRONG")
                    }
                assertEquals(HttpStatusCode.Unauthorized, res.status)
            }
            val locked =
                client.put("${SyncProtocol.ROUTE_RECEIPTS}/r1.jpg") {
                    header(SyncProtocol.HEADER_TOKEN, "WRONG")
                    setBody(validJpeg)
                }
            assertEquals(HttpStatusCode.TooManyRequests, locked.status)
        }

    @Test
    fun when_uploading_invalid_or_oversized_receipts_then_rejects() =
        testApplication {
            application {
                configureSnapLedgerSync(
                    repository = InMemoryLedgerRepository(),
                    sessionToken = token,
                    desktopName = "Hub",
                    eventBus = MutableSharedFlow<SyncEvent>(),
                    receiptImageStore = InMemoryReceiptImageStore(),
                )
            }

            val oversized = ByteArray(ReceiptInputGuard.MAX_IMAGE_BYTES + 1)
            val tooLarge =
                client.put("${SyncProtocol.ROUTE_RECEIPTS}/big.jpg") {
                    header(SyncProtocol.HEADER_TOKEN, token)
                    setBody(oversized)
                }
            assertEquals(HttpStatusCode.PayloadTooLarge, tooLarge.status)

            val corrupt =
                client.put("${SyncProtocol.ROUTE_RECEIPTS}/bad.jpg") {
                    header(SyncProtocol.HEADER_TOKEN, token)
                    setBody(pngBytes)
                }
            assertEquals(HttpStatusCode.BadRequest, corrupt.status)

            val badName =
                client.put("${SyncProtocol.ROUTE_RECEIPTS}/bad.exe") {
                    header(SyncProtocol.HEADER_TOKEN, token)
                    setBody(validJpeg)
                }
            assertEquals(HttpStatusCode.BadRequest, badName.status)
        }

    @Test
    fun when_uploading_and_fetching_valid_receipt_then_succeeds_idempotently() =
        testApplication {
            application {
                configureSnapLedgerSync(
                    repository = InMemoryLedgerRepository(),
                    sessionToken = token,
                    desktopName = "Hub",
                    eventBus = MutableSharedFlow<SyncEvent>(),
                    receiptImageStore = InMemoryReceiptImageStore(),
                )
            }

            val uploaded =
                client.put("${SyncProtocol.ROUTE_RECEIPTS}/rec_1.jpg") {
                    header(SyncProtocol.HEADER_TOKEN, token)
                    setBody(validJpeg)
                }
            assertEquals(HttpStatusCode.NoContent, uploaded.status)

            val idempotent =
                client.put("${SyncProtocol.ROUTE_RECEIPTS}/rec_1.jpg") {
                    header(SyncProtocol.HEADER_TOKEN, token)
                    setBody(validJpeg)
                }
            assertEquals(HttpStatusCode.NoContent, idempotent.status)

            val fetched =
                client.get("${SyncProtocol.ROUTE_RECEIPTS}/rec_1.jpg") {
                    header(SyncProtocol.HEADER_TOKEN, token)
                }
            assertEquals(HttpStatusCode.OK, fetched.status)
            assertEquals(ContentType.Image.JPEG, fetched.contentType()?.withoutParameters())
            assertContentEquals(validJpeg, fetched.readRawBytes())

            val missing =
                client.get("${SyncProtocol.ROUTE_RECEIPTS}/missing.jpg") {
                    header(SyncProtocol.HEADER_TOKEN, token)
                }
            assertEquals(HttpStatusCode.NotFound, missing.status)
        }
}

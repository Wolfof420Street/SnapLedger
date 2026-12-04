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

import com.wolf.snapledger.domain.ai.ReceiptInputGuard
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.sync.ReceiptFileName
import com.wolf.snapledger.domain.sync.SyncProtocol
import com.wolf.snapledger.domain.util.suspendRunCatching
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

internal suspend fun uploadPendingReceipts(
    httpClient: HttpClient,
    payload: PairingPayload,
    entries: List<LedgerEntry>,
    receiptImageStore: ReceiptImageStore,
) {
    val fileNames =
        entries
            .asSequence()
            .filter { !it.isDeleted }
            .mapNotNull { it.receiptFileName }
            .filter { ReceiptFileName.isValid(it) }
            .distinct()
    for (fileName in fileNames) {
        suspendRunCatching {
            val bytes = receiptImageStore.read(fileName) ?: return@suspendRunCatching
            val mime = ReceiptFileName.mimeTypeFor(fileName)
            httpClient.put(receiptUrl(payload, fileName)) {
                header(SyncProtocol.HEADER_TOKEN, payload.sessionToken)
                contentType(ContentType.parse(mime))
                setBody(bytes)
            }
        }
    }
}

internal suspend fun downloadMissingReceipts(
    httpClient: HttpClient,
    payload: PairingPayload,
    serverEntries: List<LedgerEntry>,
    receiptImageStore: ReceiptImageStore,
) {
    val fileNames =
        serverEntries
            .asSequence()
            .filter { !it.isDeleted }
            .mapNotNull { it.receiptFileName }
            .filter { ReceiptFileName.isValid(it) }
            .distinct()
    for (fileName in fileNames) {
        suspendRunCatching {
            if (receiptImageStore.exists(fileName)) return@suspendRunCatching
            val response =
                httpClient.get(receiptUrl(payload, fileName)) {
                    header(SyncProtocol.HEADER_TOKEN, payload.sessionToken)
                }
            if (response.status != HttpStatusCode.OK) return@suspendRunCatching
            val bytes = response.readRawBytes()
            val expectedMime = ReceiptFileName.mimeTypeFor(fileName)
            if (ReceiptInputGuard.validateImage(bytes, expectedMime).isSuccess) {
                receiptImageStore.save(fileName, bytes)
            }
        }
    }
}

private fun receiptUrl(
    payload: PairingPayload,
    fileName: String,
): String = "http://${payload.hostIp}:${payload.port}${SyncProtocol.ROUTE_RECEIPTS}/$fileName"

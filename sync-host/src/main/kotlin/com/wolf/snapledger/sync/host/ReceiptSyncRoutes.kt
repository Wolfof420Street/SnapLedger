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
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.sync.ReceiptFileName
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import java.io.ByteArrayOutputStream

private const val STREAM_BUFFER_SIZE = 8_192

internal fun Route.receiptsRoute(receiptImageStore: ReceiptImageStore) {
    put {
        val fileName = call.parameters["fileName"].orEmpty()
        if (!ReceiptFileName.isValid(fileName)) {
            call.respond(HttpStatusCode.BadRequest, "Invalid receipt filename")
            return@put
        }

        val declaredLength = call.request.contentLength()
        if (declaredLength != null && declaredLength > ReceiptInputGuard.MAX_IMAGE_BYTES) {
            call.respond(HttpStatusCode.PayloadTooLarge, "Receipt image exceeds 10 MiB limit")
            return@put
        }

        val bytes =
            readBoundedBytes(call.receiveChannel(), ReceiptInputGuard.MAX_IMAGE_BYTES)
                ?: run {
                    call.respond(HttpStatusCode.PayloadTooLarge, "Receipt image exceeds 10 MiB limit")
                    return@put
                }

        val expectedMime = ReceiptFileName.mimeTypeFor(fileName)
        if (ReceiptInputGuard.validateImage(bytes, expectedMime).isFailure) {
            call.respond(HttpStatusCode.BadRequest, "Invalid or corrupt receipt image")
            return@put
        }

        receiptImageStore.save(fileName, bytes).fold(
            onSuccess = { call.respond(HttpStatusCode.NoContent) },
            onFailure = { call.respond(HttpStatusCode.InternalServerError, "Failed to persist receipt") },
        )
    }

    get {
        val fileName = call.parameters["fileName"].orEmpty()
        if (!ReceiptFileName.isValid(fileName)) {
            call.respond(HttpStatusCode.BadRequest, "Invalid receipt filename")
            return@get
        }

        val bytes = receiptImageStore.read(fileName)
        if (bytes == null) {
            call.respond(HttpStatusCode.NotFound, "Receipt not found")
            return@get
        }

        val contentType = ContentType.parse(ReceiptFileName.mimeTypeFor(fileName))
        call.respondBytes(bytes = bytes, contentType = contentType, status = HttpStatusCode.OK)
    }
}

private suspend fun readBoundedBytes(
    channel: ByteReadChannel,
    maxBytes: Int,
): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(STREAM_BUFFER_SIZE)
    var totalRead = 0
    while (!channel.isClosedForRead) {
        val read = channel.readAvailable(buffer, 0, buffer.size)
        if (read <= 0) continue
        totalRead += read
        if (totalRead > maxBytes) return null
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

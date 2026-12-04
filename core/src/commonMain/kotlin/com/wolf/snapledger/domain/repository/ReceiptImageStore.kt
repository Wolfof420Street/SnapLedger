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
package com.wolf.snapledger.domain.repository

import com.wolf.snapledger.domain.sync.ReceiptFileName
import com.wolf.snapledger.domain.util.suspendRunCatching
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Local storage contract for receipt image binaries keyed by validated [ReceiptFileName] strings.
 */
interface ReceiptImageStore {
    /** Persists [bytes] atomically under [fileName], validating [fileName] first. */
    suspend fun save(
        fileName: String,
        bytes: ByteArray,
    ): Result<Unit>

    /** Reads the bytes stored under [fileName], or returns `null` if absent or invalid. */
    suspend fun read(fileName: String): ByteArray?

    /** Returns `true` if [fileName] is valid and exists in local storage. */
    suspend fun exists(fileName: String): Boolean

    /** Deletes the stored image for [fileName], succeeding idempotently if already absent. */
    suspend fun delete(fileName: String): Result<Unit>
}

/**
 * Thread-safe in-memory [ReceiptImageStore] fake/reference implementation for tests.
 */
class InMemoryReceiptImageStore : ReceiptImageStore {
    private val mutex = Mutex()
    private val files = mutableMapOf<String, ByteArray>()

    override suspend fun save(
        fileName: String,
        bytes: ByteArray,
    ): Result<Unit> =
        suspendRunCatching {
            ReceiptFileName.requireValid(fileName)
            mutex.withLock {
                files[fileName] = bytes.copyOf()
            }
        }

    override suspend fun read(fileName: String): ByteArray? {
        if (!ReceiptFileName.isValid(fileName)) return null
        return mutex.withLock { files[fileName]?.copyOf() }
    }

    override suspend fun exists(fileName: String): Boolean {
        if (!ReceiptFileName.isValid(fileName)) return false
        return mutex.withLock { fileName in files }
    }

    override suspend fun delete(fileName: String): Result<Unit> =
        suspendRunCatching {
            ReceiptFileName.requireValid(fileName)
            mutex.withLock { files.remove(fileName) }
            Unit
        }
}

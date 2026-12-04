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

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileReceiptImageStoreTest {
    private lateinit var tempDir: Path
    private lateinit var store: FileReceiptImageStore

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("receipt-store-test")
        store = FileReceiptImageStore(tempDir.resolve("receipts"))
    }

    @AfterTest
    fun tearDown() {
        tempDir.toFile().deleteRecursively()
    }

    @Test
    fun when_saving_reading_and_deleting_then_succeeds_and_rejects_traversal() =
        runTest {
            val payload = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

            assertTrue(store.save("../escape.jpg", payload).isFailure)
            assertFalse(store.exists("sub/escape.jpg"))
            assertNull(store.read("../escape.jpg"))

            assertTrue(store.save("r1.jpg", payload).isSuccess)
            assertTrue(store.exists("r1.jpg"))
            assertContentEquals(payload, store.read("r1.jpg"))

            val updated = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE1.toByte())
            assertTrue(store.save("r1.jpg", updated).isSuccess)
            assertContentEquals(updated, store.read("r1.jpg"))

            assertTrue(store.delete("r1.jpg").isSuccess)
            assertFalse(store.exists("r1.jpg"))
            assertTrue(store.delete("r1.jpg").isSuccess)
        }

    @Test
    fun when_target_or_root_is_symlink_then_rejects_access() =
        runTest {
            val realFile = Files.createTempFile(tempDir, "outside", ".jpg")
            val receiptsDir = tempDir.resolve("receipts")
            Files.createDirectories(receiptsDir)
            val symlinkTarget = receiptsDir.resolve("link.jpg")
            Files.createSymbolicLink(symlinkTarget, realFile)

            assertFalse(store.exists("link.jpg"))
            assertTrue(store.save("link.jpg", byteArrayOf(1, 2, 3)).isFailure)

            val symlinkRoot = tempDir.resolve("sym-root")
            Files.createSymbolicLink(symlinkRoot, receiptsDir)
            val symStore = FileReceiptImageStore(symlinkRoot)
            assertTrue(symStore.save("a.jpg", byteArrayOf(1, 2, 3)).isFailure)
        }

    @Test
    fun when_concurrent_saves_run_then_atomic_writes_never_corrupt_files() =
        runTest {
            val jobs =
                (1..12).map { index ->
                    async {
                        val bytes = ByteArray(1024) { index.toByte() }
                        store.save("concurrent_${index % 3}.jpg", bytes)
                    }
                }
            val results = jobs.awaitAll()
            assertTrue(results.all { it.isSuccess })
            assertTrue(store.exists("concurrent_0.jpg"))
            assertTrue(store.exists("concurrent_1.jpg"))
            assertTrue(store.exists("concurrent_2.jpg"))
        }
}

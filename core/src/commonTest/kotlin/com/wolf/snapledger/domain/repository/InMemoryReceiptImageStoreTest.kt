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

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InMemoryReceiptImageStoreTest {
    @Test
    fun when_saving_reading_and_deleting_then_isolates_defensive_copies_and_rejects_bad_names() =
        runTest {
            val store = InMemoryReceiptImageStore()
            val bytes = byteArrayOf(1, 2, 3, 4)

            assertTrue(store.save("../bad.jpg", bytes).isFailure)
            assertFalse(store.exists("../bad.jpg"))
            assertNull(store.read("../bad.jpg"))
            assertTrue(store.delete("../bad.jpg").isFailure)

            assertTrue(store.save("r1.jpg", bytes).isSuccess)
            bytes[0] = 99
            assertTrue(store.exists("r1.jpg"))

            val readBack = store.read("r1.jpg")
            assertContentEquals(byteArrayOf(1, 2, 3, 4), readBack)

            assertTrue(store.delete("r1.jpg").isSuccess)
            assertFalse(store.exists("r1.jpg"))
            assertNull(store.read("r1.jpg"))
        }
}

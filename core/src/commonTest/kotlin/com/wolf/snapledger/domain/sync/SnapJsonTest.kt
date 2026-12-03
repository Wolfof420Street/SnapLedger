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
package com.wolf.snapledger.domain.sync

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class SnapJsonTest {
    @Test
    fun when_decoding_unknown_enum_and_unknown_keys_then_coerces_safely() {
        // Given
        val raw =
            """
            {
              "id": "e-1",
              "merchant": "Future Shop",
              "amountCents": 1200,
              "currency": "USD",
              "category": "FUTURE_CATEGORY_V9",
              "transactionDateEpochMs": 1000,
              "syncStatus": "FUTURE_STATUS_V9",
              "updatedAtEpochMs": 2000,
              "unknownFutureField": "ignored"
            }
            """.trimIndent()

        // When
        val decoded = SnapJson.decodeFromString(LedgerEntry.serializer(), raw)

        // Then
        assertEquals(ExpenseCategory.OTHER, decoded.category)
        assertEquals(SyncStatus.LOCAL_ONLY, decoded.syncStatus)
        assertEquals("Future Shop", decoded.merchant)
    }
}

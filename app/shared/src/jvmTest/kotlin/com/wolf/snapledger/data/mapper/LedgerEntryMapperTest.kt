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
package com.wolf.snapledger.data.mapper

import com.wolf.snapledger.data.database.Ledger_entry
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.SyncStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LedgerEntryMapperTest {
    @Test
    fun when_mapping_unknown_category_and_sync_status_then_falls_back_safely() {
        // Given
        val row =
            Ledger_entry(
                id = "row-1",
                merchant = "Future Vendor",
                amount_cents = 4_200L,
                currency = "USD",
                category = "CRYPTO_GAS_V2",
                transaction_date_epoch_ms = 1_000L,
                notes = "test",
                receipt_file_name = "r1.jpg",
                is_billable = 1L,
                is_deleted = 0L,
                sync_status = "CONFLICT_V9",
                updated_at_epoch_ms = 2_000L,
            )

        // When
        val mapped = row.toDomain()

        // Then
        assertEquals(ExpenseCategory.OTHER, mapped.category)
        assertEquals(SyncStatus.LOCAL_ONLY, mapped.syncStatus)
        assertTrue(mapped.isBillable)
        assertFalse(mapped.isDeleted)
        assertEquals("r1.jpg", mapped.receiptFileName)
    }

    @Test
    fun when_mapping_known_enums_then_preserves_exact_values() {
        // Given / When / Then
        assertEquals(ExpenseCategory.AIRTIME_AND_DATA, safeExpenseCategory("AIRTIME_AND_DATA"))
        assertEquals(SyncStatus.PENDING_SYNC, safeSyncStatus("PENDING_SYNC"))
    }
}

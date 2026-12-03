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
package com.wolf.snapledger.domain.util

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncStatus
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CsvExporterTest {
    @Test
    fun when_exporting_entries_then_quotes_rfc4180_excludes_tombstones_and_neutralizes_formulas() {
        // Given
        val entries =
            listOf(
                entry("e1", "Java, \"House\"", 4_285_000L, "KES", "=SUM(A1)\nLine2", isBillable = true),
                entry("e-deleted", "Hidden Tombstone", 100L, "USD", "", isDeleted = true),
                entry("e2", "+Malicious", 500L, "USD", "@cmd"),
            )

        // When
        val csv = CsvExporter.toCsv(entries, TimeZone.UTC)

        // Then
        assertFalse(csv.contains("Hidden Tombstone"))
        assertTrue(csv.contains("\"Java, \"\"House\"\"\""))
        assertTrue(csv.contains("\"'=SUM(A1)\nLine2\""))
        assertTrue(csv.contains("'+Malicious"))
        assertTrue(csv.contains("'@cmd"))
        assertTrue(csv.contains("KES,42850.00"))
    }

    @Test
    fun when_exporting_empty_list_then_returns_header_only() {
        assertEquals(
            "id,date,merchant,currency,amount,category,billable,notes,sync_status",
            CsvExporter.toCsv(emptyList(), TimeZone.UTC),
        )
    }

    private fun entry(
        id: String,
        merchant: String,
        amountCents: Long,
        currency: String,
        notes: String,
        isBillable: Boolean = false,
        isDeleted: Boolean = false,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = merchant,
            amountCents = amountCents,
            currency = currency,
            category = ExpenseCategory.MEALS,
            transactionDateEpochMs = 0L,
            notes = notes,
            isBillable = isBillable,
            isDeleted = isDeleted,
            syncStatus = SyncStatus.SYNCED,
            updatedAtEpochMs = 1_000L,
        )
}

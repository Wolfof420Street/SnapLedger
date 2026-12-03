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
package com.wolf.snapledger.domain.model

import kotlinx.serialization.Serializable

/**
 * Represents a single expense record or soft-delete tombstone in the ledger.
 *
 * Note: [amountCents] stores minor currency units assuming 2-decimal currencies
 * (for example, `1250` represents `12.50`).
 *
 * @property id Unique entry identifier.
 * @property merchant Merchant or payee name.
 * @property amountCents Expense amount in minor units (2-decimal assumption).
 * @property currency ISO-4217 currency code (e.g., `"USD"`, `"KES"`).
 * @property category Assigned [ExpenseCategory].
 * @property transactionDateEpochMs Transaction timestamp in UTC epoch milliseconds.
 * @property notes Optional freeform note.
 * @property receiptFileName Optional local receipt attachment filename.
 * @property isBillable Whether the expense is billable to a client or project.
 * @property isDeleted Soft-delete tombstone flag for conflict-safe synchronization.
 * @property syncStatus Current [SyncStatus] of this record.
 * @property updatedAtEpochMs Last local or remote modification time in UTC epoch milliseconds.
 */
@Serializable
data class LedgerEntry(
    val id: String,
    val merchant: String,
    val amountCents: Long,
    val currency: String,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val transactionDateEpochMs: Long,
    val notes: String = "",
    val receiptFileName: String? = null,
    val isBillable: Boolean = false,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val updatedAtEpochMs: Long,
)

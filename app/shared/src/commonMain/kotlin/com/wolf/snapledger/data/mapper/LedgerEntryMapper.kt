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
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncStatus

/**
 * Maps a SQLDelight [Ledger_entry] row into a domain [LedgerEntry], falling back safely on
 * unrecognized enum values from newer peer versions.
 */
fun Ledger_entry.toDomain(): LedgerEntry =
    LedgerEntry(
        id = id,
        merchant = merchant,
        amountCents = amount_cents,
        currency = currency,
        category = safeExpenseCategory(category),
        transactionDateEpochMs = transaction_date_epoch_ms,
        notes = notes,
        receiptFileName = receipt_file_name,
        isBillable = is_billable != 0L,
        isDeleted = is_deleted != 0L,
        syncStatus = safeSyncStatus(sync_status),
        updatedAtEpochMs = updated_at_epoch_ms,
    )

/**
 * Parses [raw] into an [ExpenseCategory], returning [ExpenseCategory.OTHER] if unrecognized.
 */
fun safeExpenseCategory(raw: String): ExpenseCategory =
    ExpenseCategory.entries.firstOrNull { it.name == raw } ?: ExpenseCategory.OTHER

/**
 * Parses [raw] into a [SyncStatus], returning [SyncStatus.LOCAL_ONLY] if unrecognized.
 */
fun safeSyncStatus(raw: String): SyncStatus = SyncStatus.entries.firstOrNull { it.name == raw } ?: SyncStatus.LOCAL_ONLY

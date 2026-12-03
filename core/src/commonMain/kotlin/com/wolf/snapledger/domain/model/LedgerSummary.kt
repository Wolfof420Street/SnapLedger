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

/**
 * Aggregated ledger metrics computed over non-deleted entries in [primaryCurrency].
 *
 * Entries in currencies other than [primaryCurrency] are excluded from [totalAmountCents],
 * [billableAmountCents], and [entryCount] to avoid mixing incompatible currency units.
 *
 * @property totalAmountCents Sum of `amountCents` for non-deleted entries in [primaryCurrency] (2-decimal assumption).
 * @property billableAmountCents Sum of billable `amountCents` in [primaryCurrency].
 * @property pendingSyncCount Count of entries (including tombstones) with [SyncStatus.PENDING_SYNC].
 * @property entryCount Number of non-deleted entries in [primaryCurrency].
 * @property primaryCurrency Most frequent currency among non-deleted entries (alphabetical tie-break).
 */
data class LedgerSummary(
    val totalAmountCents: Long,
    val billableAmountCents: Long,
    val pendingSyncCount: Int,
    val entryCount: Int,
    val primaryCurrency: String,
) {
    /** Factory utilities for computing [LedgerSummary] from domain entries. */
    companion object {
        private const val DEFAULT_CURRENCY = "USD"

        /**
         * Computes a [LedgerSummary] from [entries].
         *
         * Selects [primaryCurrency] as the currency with the highest count of non-deleted entries
         * (breaking ties alphabetically), and sums only non-deleted entries in that currency.
         */
        fun from(entries: List<LedgerEntry>): LedgerSummary {
            val pendingSyncCount = entries.count { it.syncStatus == SyncStatus.PENDING_SYNC }
            val activeEntries = entries.filter { !it.isDeleted }
            if (activeEntries.isEmpty()) {
                return LedgerSummary(
                    totalAmountCents = 0L,
                    billableAmountCents = 0L,
                    pendingSyncCount = pendingSyncCount,
                    entryCount = 0,
                    primaryCurrency = DEFAULT_CURRENCY,
                )
            }

            val primaryCurrency =
                activeEntries
                    .groupingBy { it.currency }
                    .eachCount()
                    .entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .first()
                    .key

            val primaryEntries = activeEntries.filter { it.currency == primaryCurrency }
            return LedgerSummary(
                totalAmountCents = primaryEntries.sumOf { it.amountCents },
                billableAmountCents = primaryEntries.filter { it.isBillable }.sumOf { it.amountCents },
                pendingSyncCount = pendingSyncCount,
                entryCount = primaryEntries.size,
                primaryCurrency = primaryCurrency,
            )
        }
    }
}

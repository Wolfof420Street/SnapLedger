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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpendAnalyticsTest {
    @Test
    fun when_entries_empty_or_all_deleted_then_returns_zero_kes_analytics() {
        val empty = SpendAnalytics.from(emptyList())
        assertEquals("KES", empty.primaryCurrency)
        assertEquals(0L, empty.totalSpentCents)
        assertEquals(0f, empty.billableRatio)
        assertTrue(empty.categorySlices.isEmpty())

        val onlyDeleted =
            SpendAnalytics.from(
                listOf(entry(id = "d1", amountCents = 5000L, currency = "USD", isDeleted = true)),
            )
        assertEquals("KES", onlyDeleted.primaryCurrency)
        assertEquals(0L, onlyDeleted.totalSpentCents)
        assertEquals(0, onlyDeleted.entryCount)
    }

    @Test
    fun when_mixed_currencies_and_tombstones_then_isolates_primary_currency_and_breaks_ties_alphabetically() {
        val entries =
            listOf(
                entry(
                    id = "1",
                    amountCents = 10_000L,
                    currency = "USD",
                    category = ExpenseCategory.MEALS,
                    isBillable = true,
                ),
                entry(id = "2", amountCents = 20_000L, currency = "EUR", category = ExpenseCategory.TRAVEL),
                entry(id = "3", amountCents = 99_000L, currency = "USD", isDeleted = true),
            )

        val analytics = SpendAnalytics.from(entries)
        assertEquals("EUR", analytics.primaryCurrency)
        assertEquals(20_000L, analytics.totalSpentCents)
        assertEquals(0L, analytics.billableCents)
        assertEquals(20_000L, analytics.nonBillableCents)
        assertEquals(0f, analytics.billableRatio)
        assertEquals(1, analytics.entryCount)
    }

    @Test
    fun when_equal_category_totals_then_sorts_ascending_by_category_name() {
        val entries =
            listOf(
                entry(id = "1", amountCents = 5_000L, category = ExpenseCategory.TRAVEL, isBillable = true),
                entry(id = "2", amountCents = 5_000L, category = ExpenseCategory.MEALS, isBillable = false),
            )

        val analytics = SpendAnalytics.from(entries)
        assertEquals(0.5f, analytics.billableRatio)
        assertEquals(
            listOf(ExpenseCategory.MEALS, ExpenseCategory.TRAVEL),
            analytics.categorySlices.map { it.category },
        )
        assertEquals(0.5f, analytics.categorySlices[0].percentage)
    }

    @Test
    fun when_total_is_zero_or_negative_refund_then_ratios_stay_finite_and_clamped() {
        val zeroTotal =
            SpendAnalytics.from(
                listOf(entry(id = "1", amountCents = 0L, isBillable = true)),
            )
        assertEquals(0f, zeroTotal.billableRatio)
        assertEquals(0f, zeroTotal.categorySlices.single().percentage)

        val refundTotal =
            SpendAnalytics.from(
                listOf(entry(id = "2", amountCents = -1_000L, isBillable = true)),
            )
        assertEquals(0f, refundTotal.billableRatio)
        assertEquals(0f, refundTotal.categorySlices.single().percentage)
    }

    private fun entry(
        id: String,
        amountCents: Long,
        currency: String = "KES",
        category: ExpenseCategory = ExpenseCategory.OTHER,
        isBillable: Boolean = false,
        isDeleted: Boolean = false,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = "Merchant $id",
            amountCents = amountCents,
            currency = currency,
            category = category,
            transactionDateEpochMs = 1_700_000_000_000L,
            isBillable = isBillable,
            isDeleted = isDeleted,
            updatedAtEpochMs = 1_700_000_000_000L,
        )
}

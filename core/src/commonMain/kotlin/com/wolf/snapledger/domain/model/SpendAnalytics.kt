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
 * Aggregated spend share for a single [ExpenseCategory] in the primary currency.
 *
 * @property category Expense category represented by this slice.
 * @property amountCents Sum of non-deleted entry amounts in minor units for this category.
 * @property percentage Share of primary-currency total clamped to `0f..1f` (`0f` when total <= 0).
 * @property entryCount Number of non-deleted entries in this category.
 */
data class CategorySlice(
    val category: ExpenseCategory,
    val amountCents: Long,
    val percentage: Float,
    val entryCount: Int,
)

/**
 * Primary-currency spend analytics computed from non-deleted [LedgerEntry] records.
 *
 * Zero-denominator and negative/refund totals clamp [billableRatio] and slice percentages
 * safely to `0f..1f` without producing `NaN` or `Infinity`.
 *
 * @property primaryCurrency Currency with the most non-deleted entries
 * (ties broken alphabetically; `"KES"` when empty).
 * @property totalSpentCents Total spend in minor units across primary-currency non-deleted entries.
 * @property billableCents Total billable spend in minor units across primary-currency non-deleted entries.
 * @property nonBillableCents Remaining non-billable spend in minor units (`totalSpentCents - billableCents`).
 * @property billableRatio Ratio of billable spend to total spend, clamped to `0f..1f`.
 * @property entryCount Count of primary-currency non-deleted entries.
 * @property categorySlices Per-category breakdown sorted descending by [CategorySlice.amountCents],
 * then ascending by name.
 */
data class SpendAnalytics(
    val primaryCurrency: String,
    val totalSpentCents: Long,
    val billableCents: Long,
    val nonBillableCents: Long,
    val billableRatio: Float,
    val entryCount: Int,
    val categorySlices: List<CategorySlice>,
) {
    /** Factory for computing deterministic [SpendAnalytics]. */
    companion object {
        /** Default currency returned when no non-deleted entries exist. */
        const val DEFAULT_CURRENCY = "KES"

        /**
         * Computes [SpendAnalytics] from [entries], excluding tombstones (`isDeleted == true`) and
         * isolating aggregates to the deterministic primary currency.
         */
        fun from(entries: List<LedgerEntry>): SpendAnalytics {
            val active = entries.filter { !it.isDeleted }
            if (active.isEmpty()) return emptyAnalytics()

            val primaryCurrency = resolvePrimaryCurrency(active)
            val primaryEntries = active.filter { it.currency == primaryCurrency }
            val totalSpentCents = primaryEntries.sumOf { it.amountCents }
            val billableCents = primaryEntries.filter { it.isBillable }.sumOf { it.amountCents }

            return SpendAnalytics(
                primaryCurrency = primaryCurrency,
                totalSpentCents = totalSpentCents,
                billableCents = billableCents,
                nonBillableCents = totalSpentCents - billableCents,
                billableRatio = safeRatio(billableCents, totalSpentCents),
                entryCount = primaryEntries.size,
                categorySlices = buildSlices(primaryEntries, totalSpentCents),
            )
        }

        private fun emptyAnalytics(): SpendAnalytics =
            SpendAnalytics(
                primaryCurrency = DEFAULT_CURRENCY,
                totalSpentCents = 0L,
                billableCents = 0L,
                nonBillableCents = 0L,
                billableRatio = 0f,
                entryCount = 0,
                categorySlices = emptyList(),
            )

        private fun resolvePrimaryCurrency(active: List<LedgerEntry>): String =
            active
                .groupingBy { it.currency }
                .eachCount()
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .first()
                .key

        private fun buildSlices(
            primaryEntries: List<LedgerEntry>,
            totalSpentCents: Long,
        ): List<CategorySlice> =
            primaryEntries
                .groupBy { it.category }
                .map { (category, group) ->
                    val catTotal = group.sumOf { it.amountCents }
                    CategorySlice(
                        category = category,
                        amountCents = catTotal,
                        percentage = safeRatio(catTotal, totalSpentCents),
                        entryCount = group.size,
                    )
                }.sortedWith(
                    compareByDescending<CategorySlice> { it.amountCents }.thenBy { it.category.name },
                )

        private fun safeRatio(
            numerator: Long,
            denominator: Long,
        ): Float =
            if (denominator <= 0L) {
                0f
            } else {
                (numerator.toFloat() / denominator.toFloat()).coerceIn(0f, 1f)
            }
    }
}

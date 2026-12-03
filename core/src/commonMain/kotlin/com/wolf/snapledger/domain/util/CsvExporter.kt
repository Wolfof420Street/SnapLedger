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

import com.wolf.snapledger.domain.model.LedgerEntry
import kotlinx.datetime.TimeZone

/**
 * Exports active [LedgerEntry] records to RFC 4180 CSV with formula-injection neutralization.
 */
object CsvExporter {
    private const val HEADER = "id,date,merchant,currency,amount,category,billable,notes,sync_status"
    private val FORMULA_PREFIXES = setOf('=', '+', '-', '@')

    /**
     * Serializes non-deleted [entries] into an RFC 4180 CSV string using [timeZone] for dates.
     */
    fun toCsv(
        entries: List<LedgerEntry>,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): String {
        val active = entries.filter { !it.isDeleted }
        if (active.isEmpty()) return HEADER

        val rows =
            active.map { entry ->
                listOf(
                    formatTextCell(entry.id),
                    DateFormatter.formatEpochDate(entry.transactionDateEpochMs, timeZone),
                    formatTextCell(entry.merchant),
                    formatTextCell(entry.currency),
                    MoneyFormatter.formatAmountInput(entry.amountCents),
                    entry.category.name,
                    entry.isBillable.toString(),
                    formatTextCell(entry.notes),
                    entry.syncStatus.name,
                ).joinToString(",")
            }
        return (listOf(HEADER) + rows).joinToString("\n")
    }

    private fun formatTextCell(value: String): String {
        val sanitized =
            if (value.isNotEmpty() && value.first() in FORMULA_PREFIXES) {
                "'$value"
            } else {
                value
            }
        return quoteRfc4180(sanitized)
    }

    private fun quoteRfc4180(cell: String): String {
        val needsQuotes = cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return cell
        val escaped = cell.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}

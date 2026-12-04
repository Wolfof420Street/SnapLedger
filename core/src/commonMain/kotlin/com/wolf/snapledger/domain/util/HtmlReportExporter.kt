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
import com.wolf.snapledger.domain.model.SpendAnalytics
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt

/**
 * Pure Kotlin generator for self-contained, print-ready HTML client expense reports.
 */
object HtmlReportExporter {
    private const val PERCENT_SCALE = 100f

    /**
     * Renders non-deleted [entries] into a self-contained HTML report formatted in [timeZone].
     *
     * All dynamic text and attribute values are strictly HTML-escaped.
     */
    fun toHtml(
        entries: List<LedgerEntry>,
        timeZone: TimeZone,
    ): String {
        val active =
            entries
                .filter { !it.isDeleted }
                .sortedWith(compareByDescending<LedgerEntry> { it.transactionDateEpochMs }.thenBy { it.id })
        val analytics = SpendAnalytics.from(active)
        val period = formatPeriod(active, timeZone)

        return buildString {
            appendLine("<!DOCTYPE html>")
            appendLine("<html lang=\"en\">")
            appendHead()
            appendLine("<body>")
            appendLine("<header class=\"header\">")
            appendLine("<h1>SnapLedger Expense Report</h1>")
            appendLine("<p class=\"meta\">Period: ${escapeHtml(period)}</p>")
            appendLine("</header>")
            if (active.isEmpty()) {
                appendLine("<section class=\"empty\"><p>No active expense entries for this report.</p></section>")
            } else {
                appendSummaryCards(analytics)
                appendCategoryTable(analytics)
                appendEntriesTable(active, timeZone)
            }
            appendLine("</body>")
            appendLine("</html>")
        }
    }

    /** Escapes `&`, `<`, `>`, `"`, and `'` for safe HTML text and attribute interpolation. */
    fun escapeHtml(value: String): String =
        buildString(value.length) {
            for (ch in value) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&#39;")
                    else -> append(ch)
                }
            }
        }

    private fun formatPeriod(
        active: List<LedgerEntry>,
        timeZone: TimeZone,
    ): String {
        if (active.isEmpty()) return "No entries"
        val earliest = DateFormatter.formatEpochDate(active.minOf { it.transactionDateEpochMs }, timeZone)
        val latest = DateFormatter.formatEpochDate(active.maxOf { it.transactionDateEpochMs }, timeZone)
        return if (earliest == latest) earliest else "$earliest to $latest"
    }

    private fun StringBuilder.appendHead() {
        appendLine("<head>")
        appendLine("<meta charset=\"UTF-8\">")
        appendLine("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
        appendLine("<title>SnapLedger Expense Report</title>")
        appendLine("<style>")
        appendLine("body{font-family:system-ui,-apple-system,sans-serif;margin:2rem;color:#1c1b1f;background:#fff;}")
        appendLine(".header{border-bottom:2px solid #006a6a;padding-bottom:1rem;margin-bottom:1.5rem;}")
        appendLine("h1{margin:0 0 .25rem;font-size:1.5rem;}h2{margin:1.5rem 0 .75rem;font-size:1.15rem;}")
        appendLine(".meta{margin:0;color:#49454f;font-size:.9rem;}")
        appendLine(".cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:1rem;}")
        appendLine(".card{border:1px solid #cac4d0;border-radius:8px;padding:.75rem 1rem;background:#f7f9f9;}")
        appendLine(".label{font-size:.8rem;color:#49454f;}.value{font-size:1.2rem;font-weight:700;margin-top:.25rem;}")
        appendLine("table{width:100%;border-collapse:collapse;margin-top:.5rem;font-size:.9rem;}")
        appendLine("th,td{border:1px solid #e0e0e0;padding:.5rem;text-align:left;}")
        appendLine("th{background:#f0f4f4;}td.num,th.num{text-align:right;}")
        appendLine(".empty{padding:2rem;border:1px dashed #cac4d0;border-radius:8px;text-align:center;color:#49454f;}")
        appendLine("@media print{body{margin:.5in;}}")
        appendLine("</style>")
        appendLine("</head>")
    }

    private fun StringBuilder.appendSummaryCards(analytics: SpendAnalytics) {
        val currency = analytics.primaryCurrency
        val total = MoneyFormatter.formatCents(analytics.totalSpentCents, currency)
        val billable = MoneyFormatter.formatCents(analytics.billableCents, currency)
        val nonBillable = MoneyFormatter.formatCents(analytics.nonBillableCents, currency)
        appendLine("<section class=\"cards\">")
        appendCard("Primary Currency", currency)
        appendCard("Total (${analytics.entryCount} entries)", total)
        appendCard("Billable", billable)
        appendCard("Non-Billable", nonBillable)
        appendLine("</section>")
    }

    private fun StringBuilder.appendCard(
        label: String,
        value: String,
    ) {
        appendLine("<div class=\"card\"><div class=\"label\">${escapeHtml(label)}</div>")
        appendLine("<div class=\"value\">${escapeHtml(value)}</div></div>")
    }

    private fun StringBuilder.appendCategoryTable(analytics: SpendAnalytics) {
        appendLine("<h2>Category Breakdown (${escapeHtml(analytics.primaryCurrency)})</h2>")
        appendLine("<table><thead><tr><th>Category</th><th class=\"num\">Entries</th>")
        appendLine("<th class=\"num\">Share</th><th class=\"num\">Amount</th></tr></thead><tbody>")
        analytics.categorySlices.forEach { slice ->
            val sharePct = "${(slice.percentage * PERCENT_SCALE).roundToInt()}%"
            val amount = MoneyFormatter.formatCents(slice.amountCents, analytics.primaryCurrency)
            appendLine(
                "<tr><td>${escapeHtml(slice.category.name)}</td>" +
                    "<td class=\"num\">${slice.entryCount}</td>" +
                    "<td class=\"num\">${escapeHtml(sharePct)}</td>" +
                    "<td class=\"num\">${escapeHtml(amount)}</td></tr>",
            )
        }
        appendLine("</tbody></table>")
    }

    private fun StringBuilder.appendEntriesTable(
        active: List<LedgerEntry>,
        timeZone: TimeZone,
    ) {
        appendLine("<h2>Itemized Entries</h2>")
        appendLine("<table><thead><tr><th>Date</th><th>Merchant</th><th>Category</th><th>Billable</th>")
        appendLine("<th>Currency</th><th class=\"num\">Amount</th><th>Receipt</th><th>Notes</th></tr></thead><tbody>")
        active.forEach { entry ->
            val date = DateFormatter.formatEpochDate(entry.transactionDateEpochMs, timeZone)
            val amount = MoneyFormatter.formatCents(entry.amountCents, entry.currency)
            val billable = if (entry.isBillable) "Yes" else "No"
            val receipt = entry.receiptFileName ?: ""
            appendLine(
                "<tr><td>${escapeHtml(date)}</td><td>${escapeHtml(entry.merchant)}</td>" +
                    "<td>${escapeHtml(entry.category.name)}</td><td>$billable</td>" +
                    "<td>${escapeHtml(entry.currency)}</td><td class=\"num\">${escapeHtml(amount)}</td>" +
                    "<td>${escapeHtml(receipt)}</td><td>${escapeHtml(entry.notes)}</td></tr>",
            )
        }
        appendLine("</tbody></table>")
    }
}

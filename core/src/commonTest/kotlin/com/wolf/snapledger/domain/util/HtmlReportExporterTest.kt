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
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HtmlReportExporterTest {
    @Test
    fun when_no_active_entries_then_renders_clean_empty_state() {
        val deletedOnly =
            listOf(
                LedgerEntry(
                    id = "del-1",
                    merchant = "Hidden",
                    amountCents = 5000L,
                    currency = "KES",
                    category = ExpenseCategory.OTHER,
                    transactionDateEpochMs = 1_700_000_000_000L,
                    isDeleted = true,
                    updatedAtEpochMs = 1_700_000_000_000L,
                ),
            )

        val html = HtmlReportExporter.toHtml(deletedOnly, TimeZone.UTC)
        assertTrue(html.contains("No active expense entries for this report."))
        assertFalse(html.contains("Hidden"))
    }

    @Test
    fun when_entries_contain_html_characters_then_escapes_all_dynamic_fields() {
        val xssMerchant = """<script>alert("xss")</script> & 'Co'"""
        val xssNotes = """<img src=x onerror="steal()">"""
        val entry =
            LedgerEntry(
                id = "e1",
                merchant = xssMerchant,
                amountCents = 145_000L,
                currency = "KES",
                category = ExpenseCategory.MEALS,
                transactionDateEpochMs = 1_700_000_000_000L,
                notes = xssNotes,
                isBillable = true,
                receiptFileName = "rec_1.jpg",
                updatedAtEpochMs = 1_700_000_000_000L,
            )

        val html = HtmlReportExporter.toHtml(listOf(entry), TimeZone.UTC)
        assertFalse(html.contains("<script>"))
        assertFalse(html.contains("<img src=x"))
        assertTrue(html.contains("&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt; &amp; &#39;Co&#39;"))
        assertTrue(html.contains("&lt;img src=x onerror=&quot;steal()&quot;&gt;"))
        assertTrue(html.contains("rec_1.jpg"))
        assertTrue(html.contains("KES 1,450.00"))
    }
}

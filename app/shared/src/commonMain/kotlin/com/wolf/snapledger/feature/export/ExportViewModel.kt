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
package com.wolf.snapledger.feature.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.util.CsvExporter
import com.wolf.snapledger.domain.util.HtmlReportExporter
import com.wolf.snapledger.domain.util.MoneyFormatter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.TimeZone

/**
 * UI state for the CSV Export screen.
 *
 * @property csvText Full RFC 4180 CSV export of non-deleted entries.
 * @property htmlReport Self-contained print-ready HTML expense report.
 * @property entryCount Number of active entries in the primary currency.
 * @property formattedTotal Pre-formatted primary-currency total string.
 * @property primaryCurrency Primary currency code from [com.wolf.snapledger.domain.model.LedgerSummary].
 */
data class ExportUiState(
    val csvText: String = "",
    val htmlReport: String = "",
    val entryCount: Int = 0,
    val formattedTotal: String = MoneyFormatter.formatCents(0L, "USD"),
    val primaryCurrency: String = "USD",
)

/**
 * ViewModel providing reactive CSV export text and summary totals.
 */
class ExportViewModel(
    repository: LedgerRepository,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) : ViewModel() {
    /** Reactive UI state for the Export screen. */
    val uiState: StateFlow<ExportUiState> =
        combine(
            repository.observeAllEntries(),
            repository.observeSummary(),
        ) { entries, summary ->
            ExportUiState(
                csvText = CsvExporter.toCsv(entries, timeZone),
                htmlReport = HtmlReportExporter.toHtml(entries, timeZone),
                entryCount = summary.entryCount,
                formattedTotal = MoneyFormatter.formatCents(summary.totalAmountCents, summary.primaryCurrency),
                primaryCurrency = summary.primaryCurrency,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ExportUiState(),
        )

    /** Constants for [ExportViewModel]. */
    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}

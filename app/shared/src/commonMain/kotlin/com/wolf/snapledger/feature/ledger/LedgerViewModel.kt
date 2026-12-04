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
package com.wolf.snapledger.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wolf.snapledger.data.sync.LanHubGateway
import com.wolf.snapledger.data.sync.SyncCoordinator
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.LedgerSummary
import com.wolf.snapledger.domain.model.SpendAnalytics
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.util.IdGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * UI state for the Ledger screen.
 *
 * @property entries Filtered active entries ordered by date descending.
 * @property summary Aggregated summary over all active entries in primary currency.
 * @property analytics Category and billable breakdown in primary currency.
 * @property searchQuery Current merchant/notes search filter.
 * @property selectedCategory Optional category filter (`null` means All).
 * @property selectedEntry Currently selected entry for the detail/edit panel.
 * @property totalActiveCount Total number of active (unfiltered) entries.
 */
data class LedgerUiState(
    val entries: List<LedgerEntry> = emptyList(),
    val summary: LedgerSummary = LedgerSummary.from(emptyList()),
    val analytics: SpendAnalytics = SpendAnalytics.from(emptyList()),
    val searchQuery: String = "",
    val selectedCategory: ExpenseCategory? = null,
    val selectedEntry: LedgerEntry? = null,
    val totalActiveCount: Int = 0,
)

/**
 * ViewModel for browsing, filtering, editing, and soft-deleting ledger entries.
 */
class LedgerViewModel(
    private val repository: LedgerRepository,
    private val lanHubGateway: LanHubGateway,
    private val syncCoordinator: SyncCoordinator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : ViewModel() {
    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<ExpenseCategory?>(null)
    private val selectedEntryId = MutableStateFlow<String?>(null)

    /** Reactive UI state for the Ledger screen. */
    val uiState: StateFlow<LedgerUiState> =
        combine(
            repository.observeAllEntries(),
            repository.observeSummary(),
            searchQuery,
            selectedCategory,
            selectedEntryId,
        ) { allEntries, summary, query, category, selectedId ->
            val filtered = filterEntries(allEntries, query, category)
            val selected = selectedId?.let { id -> allEntries.firstOrNull { it.id == id } }
            LedgerUiState(
                entries = filtered,
                summary = summary,
                analytics = SpendAnalytics.from(allEntries),
                searchQuery = query,
                selectedCategory = category,
                selectedEntry = selected,
                totalActiveCount = allEntries.size,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = LedgerUiState(),
        )

    /** Updates the merchant/notes search query. */
    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    /** Updates the optional [ExpenseCategory] filter (`null` for All). */
    fun onCategoryFilterSelected(category: ExpenseCategory?) {
        selectedCategory.value = category
    }

    /** Selects [entry] to inspect or edit in the detail panel. */
    fun onSelectEntry(entry: LedgerEntry) {
        selectedEntryId.value = entry.id
    }

    /** Closes the entry detail panel. */
    fun onDismissDetail() {
        selectedEntryId.value = null
    }

    /**
     * Updates mutable fields ([category], [isBillable], [notes]) on [entryId], refreshing
     * `updatedAtEpochMs` and propagating sync state per hub/spoke rules.
     */
    fun onSaveEntryEdits(
        entryId: String,
        category: ExpenseCategory,
        isBillable: Boolean,
        notes: String,
    ) {
        val current =
            uiState.value.entries.firstOrNull { it.id == entryId }
                ?: uiState.value.selectedEntry?.takeIf { it.id == entryId }
                ?: return

        val updated =
            current.copy(
                category = category,
                isBillable = isBillable,
                notes = notes.trim(),
                syncStatus = targetWriteSyncStatus(),
                updatedAtEpochMs = clock.now().toEpochMilliseconds(),
            )
        viewModelScope.launch {
            repository.upsertEntry(updated)
            notifyAfterWrite()
            selectedEntryId.value = null
        }
    }

    /** Soft-deletes the entry matching [entryId] and triggers sync notification. */
    fun onDeleteEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteEntry(entryId)
            notifyAfterWrite()
            if (selectedEntryId.value == entryId) {
                selectedEntryId.value = null
            }
        }
    }

    /** Seeds synthetic sample entries across categories and currencies (P2 demo helper). */
    fun onLoadSampleEntries() {
        val now = clock.now().toEpochMilliseconds()
        val status = targetWriteSyncStatus()
        val samples = buildSampleEntries(now, status)
        viewModelScope.launch {
            samples.forEach { repository.upsertEntry(it) }
            notifyAfterWrite()
        }
    }

    private fun filterEntries(
        entries: List<LedgerEntry>,
        query: String,
        category: ExpenseCategory?,
    ): List<LedgerEntry> {
        val trimmed = query.trim()
        return entries.filter { entry ->
            val matchesCategory = category == null || entry.category == category
            val matchesQuery =
                trimmed.isEmpty() ||
                    entry.merchant.contains(trimmed, ignoreCase = true) ||
                    entry.notes.contains(trimmed, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    private fun targetWriteSyncStatus(): SyncStatus =
        if (lanHubGateway.isHubSupported) SyncStatus.SYNCED else SyncStatus.PENDING_SYNC

    private suspend fun notifyAfterWrite() {
        if (lanHubGateway.isHubSupported) {
            lanHubGateway.notifyEntriesChanged()
        } else {
            syncCoordinator.requestSync()
        }
    }

    private fun buildSampleEntries(
        now: Long,
        status: SyncStatus,
    ): List<LedgerEntry> =
        listOf(
            sampleEntry("Java House", SAMPLE_MEALS_CENTS, "KES", ExpenseCategory.MEALS, true, now, status, 0L),
            sampleEntry(
                "Safaricom Fiber",
                SAMPLE_AIRTIME_CENTS,
                "KES",
                ExpenseCategory.AIRTIME_AND_DATA,
                true,
                now,
                status,
                1L,
            ),
            sampleEntry("Kenya Airways", SAMPLE_TRAVEL_CENTS, "KES", ExpenseCategory.TRAVEL, true, now, status, 2L),
            sampleEntry("Naivas Office", SAMPLE_OFFICE_CENTS, "KES", ExpenseCategory.OFFICE, false, now, status, DAY_3),
            sampleEntry(
                "JetBrains All Products",
                SAMPLE_SOFTWARE_CENTS,
                "USD",
                ExpenseCategory.SOFTWARE,
                true,
                now,
                status,
                DAY_4,
            ),
            sampleEntry(
                "Anker USB-C Dock",
                SAMPLE_EQUIPMENT_CENTS,
                "USD",
                ExpenseCategory.EQUIPMENT,
                false,
                now,
                status,
                DAY_5,
            ),
        )

    @Suppress("LongParameterList")
    private fun sampleEntry(
        merchant: String,
        amountCents: Long,
        currency: String,
        category: ExpenseCategory,
        isBillable: Boolean,
        now: Long,
        status: SyncStatus,
        offsetDays: Long,
    ): LedgerEntry =
        LedgerEntry(
            id = idGenerator.generate(),
            merchant = merchant,
            amountCents = amountCents,
            currency = currency,
            category = category,
            transactionDateEpochMs = now - offsetDays * MILLIS_PER_DAY,
            notes = "",
            isBillable = isBillable,
            syncStatus = status,
            updatedAtEpochMs = now,
        )

    /** Constants for [LedgerViewModel]. */
    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val MILLIS_PER_DAY = 86_400_000L
        private const val SAMPLE_MEALS_CENTS = 145_000L
        private const val SAMPLE_AIRTIME_CENTS = 450_000L
        private const val SAMPLE_TRAVEL_CENTS = 2_850_000L
        private const val SAMPLE_OFFICE_CENTS = 320_000L
        private const val SAMPLE_SOFTWARE_CENTS = 24_900L
        private const val SAMPLE_EQUIPMENT_CENTS = 8_999L
        private const val DAY_3 = 3L
        private const val DAY_4 = 4L
        private const val DAY_5 = 5L
    }
}

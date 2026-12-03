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
package com.wolf.snapledger.domain.repository

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.LedgerSummary
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.sync.LastWriteWins
import com.wolf.snapledger.domain.util.suspendRunCatching
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/**
 * Thread-safe in-memory [LedgerRepository] backed by a [Mutex]-guarded map.
 *
 * Uses [LastWriteWins] for conflict resolution, preserves soft-delete tombstones for sync,
 * and enforces compare-and-set semantics in [markEntriesSynced].
 *
 * @property clock [Clock] used to timestamp soft-delete tombstones.
 */
class InMemoryLedgerRepository(
    private val clock: Clock = Clock.System,
) : LedgerRepository {
    private val mutex = Mutex()
    private val store = linkedMapOf<String, LedgerEntry>()
    private val entriesFlow = MutableStateFlow<List<LedgerEntry>>(emptyList())

    override fun observeAllEntries(): Flow<List<LedgerEntry>> =
        entriesFlow.map { list ->
            list.filter { !it.isDeleted }.sortedWith(ENTRY_ORDER)
        }

    override fun observeEntriesByCategory(category: ExpenseCategory): Flow<List<LedgerEntry>> =
        observeAllEntries().map { list -> list.filter { it.category == category } }

    override fun observeSummary(): Flow<LedgerSummary> =
        observeAllEntries().map { entries -> LedgerSummary.from(entries) }

    override suspend fun getPendingSyncEntries(): List<LedgerEntry> =
        mutex.withLock {
            store.values
                .filter { it.syncStatus == SyncStatus.PENDING_SYNC }
                .sortedWith(compareBy<LedgerEntry> { it.updatedAtEpochMs }.thenBy { it.id })
        }

    override suspend fun getAllEntriesForSync(): List<LedgerEntry> =
        mutex.withLock {
            store.values.sortedWith(ENTRY_ORDER)
        }

    override suspend fun upsertEntry(entry: LedgerEntry): Result<Unit> =
        suspendRunCatching {
            mutex.withLock {
                store[entry.id] = entry
                publishSnapshot()
            }
        }

    override suspend fun upsertAllByLastWriteWins(entries: List<LedgerEntry>): Result<Int> =
        suspendRunCatching {
            mutex.withLock {
                var appliedCount = 0
                for (incoming in entries) {
                    val existing = store[incoming.id]
                    if (LastWriteWins.shouldApply(existing, incoming)) {
                        store[incoming.id] = incoming.copy(syncStatus = SyncStatus.SYNCED)
                        appliedCount++
                    }
                }
                if (appliedCount > 0) {
                    publishSnapshot()
                }
                appliedCount
            }
        }

    override suspend fun markEntriesSynced(pushed: List<LedgerEntry>): Result<Unit> =
        suspendRunCatching {
            mutex.withLock {
                var changed = false
                for (entry in pushed) {
                    val existing = store[entry.id]
                    if (existing != null && existing.updatedAtEpochMs == entry.updatedAtEpochMs) {
                        store[entry.id] = existing.copy(syncStatus = SyncStatus.SYNCED)
                        changed = true
                    }
                }
                if (changed) {
                    publishSnapshot()
                }
            }
        }

    override suspend fun deleteEntry(id: String): Result<Unit> =
        suspendRunCatching {
            mutex.withLock {
                val existing = store[id] ?: return@withLock
                store[id] =
                    existing.copy(
                        isDeleted = true,
                        syncStatus = SyncStatus.PENDING_SYNC,
                        updatedAtEpochMs = clock.now().toEpochMilliseconds(),
                    )
                publishSnapshot()
            }
        }

    private fun publishSnapshot() {
        entriesFlow.value = store.values.toList()
    }

    /** Ordering constants for [InMemoryLedgerRepository]. */
    companion object {
        private val ENTRY_ORDER =
            compareByDescending<LedgerEntry> { it.transactionDateEpochMs }.thenBy { it.id }
    }
}

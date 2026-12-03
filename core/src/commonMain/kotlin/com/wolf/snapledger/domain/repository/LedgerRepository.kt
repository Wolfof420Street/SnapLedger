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
import kotlinx.coroutines.flow.Flow

/**
 * Contract for reading, observing, and synchronizing [LedgerEntry] records.
 */
interface LedgerRepository {
    /** Observes all non-deleted ledger entries ordered by transaction date descending. */
    fun observeAllEntries(): Flow<List<LedgerEntry>>

    /** Observes non-deleted ledger entries filtered by [category], ordered by date descending. */
    fun observeEntriesByCategory(category: ExpenseCategory): Flow<List<LedgerEntry>>

    /** Observes reactive [LedgerSummary] metrics over the current ledger entries. */
    fun observeSummary(): Flow<LedgerSummary>

    /** Returns all entries (including soft-delete tombstones) queued with `PENDING_SYNC`. */
    suspend fun getPendingSyncEntries(): List<LedgerEntry>

    /** Returns all entries including soft-delete tombstones for full-state hub synchronization. */
    suspend fun getAllEntriesForSync(): List<LedgerEntry>

    /** Inserts or replaces [entry] in the local store. */
    suspend fun upsertEntry(entry: LedgerEntry): Result<Unit>

    /**
     * Merges incoming [entries] using Last-Write-Wins on `updatedAtEpochMs` inside a single transaction.
     *
     * An incoming entry overwrites the local row only when `incoming.updatedAtEpochMs > existing.updatedAtEpochMs`
     * (or when no local row exists). Equal timestamps preserve the local row. Accepted rows are stored
     * with `SYNCED` status. Returns the count of rows inserted or updated.
     */
    suspend fun upsertAllByLastWriteWins(entries: List<LedgerEntry>): Result<Int>

    /**
     * Marks each entry in [pushed] as `SYNCED` without modifying `updatedAtEpochMs`,
     * only if the stored `updatedAtEpochMs` still equals the pushed version.
     */
    suspend fun markEntriesSynced(pushed: List<LedgerEntry>): Result<Unit>

    /** Soft-deletes the entry matching [id] by marking it as a `PENDING_SYNC` tombstone. */
    suspend fun deleteEntry(id: String): Result<Unit>
}
